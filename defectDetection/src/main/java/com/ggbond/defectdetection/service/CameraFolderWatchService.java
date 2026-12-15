package com.ggbond.defectdetection.service;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.io.FileUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ggbond.defectdetection.common.Result;
import com.ggbond.defectdetection.pojo.CameraWatchRecord;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLConnection;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 工业相机抓拍图片接收、存储与 AI 检测服务。
 * <p>
 * 图片统一落到 {@code detection.image.dir}（实时检测页图片墙目录），
 * 上传后异步调用 AI 服务，检测结果写回 camera_watch_record 表。
 * <p>
 * AI 服务支持两种模式，通过 {@code ai.detect.mode} 切换：
 * <ul>
 *     <li>{@code yolo}：本地 YOLO 服务（POST base64，返回缺陷框列表）</li>
 *     <li>{@code qualified}：现场判定服务（GET 传物理路径，返回带框图与合格判定）</li>
 * </ul>
 */
@Slf4j
@Service
public class CameraFolderWatchService {

    /** 相机图片存储目录，与实时检测页图片墙共用 */
    @Value("${detection.image.dir:./detectPicture/2}")
    private String serverWatchDir;

    /** AI 检测模式：yolo / qualified */
    @Value("${ai.detect.mode:yolo}")
    private String aiMode;

    /** 本地 YOLO 服务地址（predict/main.py） */
    @Value("${ai.detect.yolo.url:http://127.0.0.1:8090/detect}")
    private String yoloUrl;

    /** 现场判定服务地址 */
    @Value("${ai.detect.qualified.url:http://192.168.1.3:9001/Qualified}")
    private String qualifiedUrl;

    /** AI 调用超时（毫秒） */
    @Value("${ai.detect.timeout:15000}")
    private int aiTimeout;

    @Autowired
    private CameraWatchRecordService recordService;

    private WatchService watchService;
    private ExecutorService executorService;
    private ScheduledExecutorService scanExecutorService;

    /** AI 异步检测线程池，避免阻塞上传请求 */
    private final ExecutorService aiExecutor = Executors.newFixedThreadPool(2);

    private volatile boolean isRunning = false;

    /** 已处理文件名，避免目录监听重复检测 */
    private final Set<String> processedFileNames = Collections.synchronizedSet(new HashSet<>());

    /** 识别结果内存缓存（fileName -> 结果） */
    private final Map<String, Map<String, Object>> aiResultCache = new ConcurrentHashMap<>();

    private static final DateTimeFormatter FILE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private static final String ANNOTATED_PREFIX = "annotated_";

    // ==================== 上传 ====================

    /**
     * 接收本地监听脚本上传的相机图片：落盘 + 入库 + 异步触发 AI 检测
     */
    public synchronized Result<CameraWatchRecord> saveUploadedImage(MultipartFile file, String customFileName) {
        if (file == null || file.isEmpty()) {
            return Result.fail("上传的图片文件为空");
        }

        try {
            File targetDir = new File(this.serverWatchDir);
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                return Result.fail("服务器存储目录创建失败: " + this.serverWatchDir);
            }

            String originalName = (customFileName != null && !customFileName.trim().isEmpty())
                    ? customFileName.trim()
                    : file.getOriginalFilename();
            if (originalName == null || originalName.isEmpty()) {
                originalName = "camera_capture.jpg";
            }
            // 只取文件名部分，防止客户端传带路径的名字
            originalName = new File(originalName).getName();

            String ext = ".jpg";
            if (originalName.contains(".")) {
                ext = originalName.substring(originalName.lastIndexOf("."));
            }

            String timestamp = LocalDateTime.now().format(FILE_TIME_FORMATTER);
            String storedName = "camera_" + timestamp + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;

            File destFile = new File(targetDir, storedName);
            file.transferTo(destFile.getAbsoluteFile());

            CameraWatchRecord record = new CameraWatchRecord();
            record.setFileName(originalName);
            record.setStoredName(storedName);
            record.setFilePath(destFile.getAbsolutePath().replace("\\", "/"));
            record.setWebUrl(buildWebUrl(storedName));
            record.setFileSize(String.format("%.2f KB", file.getSize() / 1024.0));
            record.setFileBytes(file.getSize());
            record.setUploadTime(LocalDateTime.now());
            record.setServerWatchDir(this.serverWatchDir);
            record.setStatus("检测中");
            record.setDefectCount(0);
            recordService.save(record);

            processedFileNames.add(storedName);

            // 异步调用 AI，避免上传请求被推理耗时阻塞
            final Integer recordId = record.getId();
            final File imageFile = destFile;
            aiExecutor.submit(() -> runDetect(recordId, imageFile));

            log.info("📸 相机图片已存盘并提交检测: id={}, 原始名={}, 存盘名={}", recordId, originalName, storedName);
            return Result.success("图片上传成功，已提交检测", record);
        } catch (Exception e) {
            log.error("保存上传图片失败:", e);
            return Result.fail("保存上传图片失败: " + e.getMessage());
        }
    }

    // ==================== AI 检测 ====================

    private void runDetect(Integer recordId, File imageFile) {
        try {
            Map<String, Object> ai = callAi(imageFile);
            applyAiResult(recordId, imageFile, ai);
        } catch (Exception e) {
            log.error("AI 检测失败: id={}, file={}, 原因={}", recordId, imageFile.getName(), e.getMessage());
            CameraWatchRecord failed = new CameraWatchRecord();
            failed.setId(recordId);
            failed.setStatus("检测失败");
            failed.setAiStatus("检测失败: " + e.getMessage());
            failed.setDetectTime(LocalDateTime.now());
            recordService.updateById(failed);
        }
    }

    /**
     * 按配置的模式调用 AI 服务
     */
    private Map<String, Object> callAi(File imageFile) {
        if (!imageFile.exists() || imageFile.length() == 0) {
            throw new IllegalStateException("图片文件不存在或为空");
        }
        if (imageFile.getName().startsWith(ANNOTATED_PREFIX)) {
            throw new IllegalStateException("带框结果图无需再次检测");
        }

        String mode = aiMode == null ? "yolo" : aiMode.trim().toLowerCase();
        Map<String, Object> result = "qualified".equals(mode)
                ? callQualified(imageFile)
                : callYolo(imageFile);

        aiResultCache.put(imageFile.getName(), result);
        return result;
    }

    /**
     * 本地 YOLO 服务：POST form imgurl=base64，返回 {imgBase64, defections[]}
     */
    private Map<String, Object> callYolo(File imageFile) {
        String base64 = Base64.encode(FileUtil.readBytes(imageFile));
        log.info("🚀 调用 YOLO 检测服务: url={}, file={}", yoloUrl, imageFile.getName());

        HttpResponse response = HttpRequest.post(yoloUrl)
                .form("imgurl", base64)
                .timeout(aiTimeout)
                .execute();

        if (response == null || !response.isOk()) {
            throw new IllegalStateException("YOLO 服务响应异常: " + (response == null ? "无响应" : response.getStatus()));
        }

        JSONObject resObj = JSONUtil.parseObj(response.body());
        JSONArray defections = resObj.getJSONArray("defections");
        int defectCount = defections == null ? 0 : defections.size();

        double confidence = 0D;
        if (defections != null && defectCount > 0) {
            double sum = 0D;
            int scored = 0;
            for (int i = 0; i < defectCount; i++) {
                Double score = defections.getJSONObject(i).getDouble("score");
                if (score != null) {
                    sum += score;
                    scored++;
                }
            }
            confidence = scored > 0 ? sum / scored : 0D;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("annotatedBase64", resObj.getStr("imgBase64"));
        result.put("defectCount", defectCount);
        result.put("confidence", confidence);
        result.put("isQualified", defectCount == 0 ? 1 : 0);
        result.put("aiStatus", defectCount > 0 ? "检出 " + defectCount + " 处缺陷" : "未检出缺陷");
        result.put("defectionsJson", defections == null ? "[]" : defections.toString());
        return result;
    }

    /**
     * 现场判定服务：GET 传图片物理路径，返回带框图与合格判定
     */
    private Map<String, Object> callQualified(File imageFile) {
        String absPath = imageFile.getAbsolutePath().replace("\\", "/");
        log.info("🚀 调用判定服务: url={}, file={}", qualifiedUrl, imageFile.getName());

        HttpResponse response = HttpRequest.get(qualifiedUrl)
                .form("path", absPath)
                .form("file_path", absPath)
                .form("fileName", imageFile.getName())
                .form("image_name", imageFile.getName())
                .timeout(aiTimeout)
                .execute();

        if (response == null || !response.isOk()) {
            throw new IllegalStateException("判定服务响应异常: " + (response == null ? "无响应" : response.getStatus()));
        }

        JSONObject resObj = JSONUtil.parseObj(response.body());
        JSONObject dataObj = resObj.getJSONObject("data");
        if (dataObj == null) {
            dataObj = resObj;
        }

        // 兼容 data.data.image.image_base64 等多层嵌套
        String annotatedBase64 = null;
        JSONObject innerData = dataObj.getJSONObject("data");
        if (innerData != null) {
            JSONObject innerImage = innerData.getJSONObject("image");
            if (innerImage != null) {
                annotatedBase64 = innerImage.getStr("image_base64");
                if (annotatedBase64 == null || annotatedBase64.isEmpty()) {
                    annotatedBase64 = innerImage.getStr("image");
                }
            }
        }
        if (isBlankBase64(annotatedBase64)) {
            JSONObject imageObj = dataObj.getJSONObject("image");
            if (imageObj != null) {
                annotatedBase64 = imageObj.getStr("image_base64");
            }
        }
        if (isBlankBase64(annotatedBase64)) {
            annotatedBase64 = dataObj.getStr("image_base64");
        }
        if (isBlankBase64(annotatedBase64)) {
            annotatedBase64 = resObj.getStr("image_base64");
        }

        Double confidence = dataObj.getDouble("confidence");
        String status = dataObj.getStr("status");
        Boolean isQualified = dataObj.getBool("is_qualified");
        if (isQualified == null) {
            isQualified = dataObj.getBool("qualified");
        }
        if (isQualified == null) {
            isQualified = dataObj.getBool("is_reset");
        }
        if (isQualified == null && dataObj.get("bbox") == null) {
            isQualified = true;
        }

        if (status == null || status.isEmpty()) {
            status = Boolean.TRUE.equals(isQualified) ? "合格" : "不合格";
        }
        if (confidence == null || confidence <= 0) {
            confidence = 0.95;
        }

        int defectCount = Boolean.TRUE.equals(isQualified) ? 0 : 1;

        Map<String, Object> result = new HashMap<>();
        result.put("annotatedBase64", annotatedBase64);
        result.put("defectCount", defectCount);
        result.put("confidence", confidence);
        result.put("isQualified", isQualified == null ? null : (isQualified ? 1 : 0));
        result.put("aiStatus", status);
        result.put("defectionsJson", "[]");
        return result;
    }

    private boolean isBlankBase64(String value) {
        return value == null || value.trim().length() < 50;
    }

    /**
     * 把 AI 结果落盘（带框图）并写回记录
     */
    private void applyAiResult(Integer recordId, File imageFile, Map<String, Object> ai) {
        String annotatedName = null;
        String annotatedBase64 = (String) ai.get("annotatedBase64");

        if (!isBlankBase64(annotatedBase64)) {
            String data = annotatedBase64;
            if (data.contains(",")) {
                data = data.substring(data.indexOf(",") + 1);
            }
            annotatedName = ANNOTATED_PREFIX + imageFile.getName();
            File annotatedFile = new File(imageFile.getParentFile(), annotatedName);
            try (FileOutputStream fos = new FileOutputStream(annotatedFile)) {
                fos.write(Base64.decode(data));
                fos.flush();
                processedFileNames.add(annotatedName);
                log.info("🎯 已生成带框结果图: {}", annotatedName);
            } catch (IOException e) {
                log.warn("保存带框结果图失败: {}", e.getMessage());
                annotatedName = null;
            }
        }

        CameraWatchRecord update = new CameraWatchRecord();
        update.setId(recordId);
        update.setAnnotatedName(annotatedName);
        update.setAiStatus((String) ai.get("aiStatus"));
        update.setConfidence(toDouble(ai.get("confidence")));
        update.setIsQualified(toInteger(ai.get("isQualified")));
        update.setDefectCount(toInteger(ai.get("defectCount")));
        update.setDefectionsJson((String) ai.get("defectionsJson"));
        update.setDetectTime(LocalDateTime.now());
        update.setStatus("已检测");
        recordService.updateById(update);

        log.info("✅ AI 检测完成: id={}, 状态={}, 缺陷数={}", recordId, ai.get("aiStatus"), ai.get("defectCount"));
    }

    private Double toDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return null;
    }

    private Integer toInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return null;
    }

    // ==================== 查询 ====================

    /**
     * 已完成检测的记录（实时检测页右侧图谱使用），按检测时间倒序
     */
    public List<CameraWatchRecord> getDetectedRecords(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        LambdaQueryWrapper<CameraWatchRecord> lqw = new LambdaQueryWrapper<>();
        lqw.eq(CameraWatchRecord::getStatus, "已检测")
                .orderByDesc(CameraWatchRecord::getDetectTime)
                .last("LIMIT " + safeLimit);
        return recordService.list(lqw);
    }

    /**
     * 当前状态与图片列表（物理目录扫描 + 数据库 AI 结果）
     */
    public Map<String, Object> getStatusAndImages() {
        Map<String, Object> map = new HashMap<>();
        map.put("running", this.isRunning);
        map.put("watchDir", this.serverWatchDir);
        map.put("aiMode", this.aiMode);

        List<Map<String, Object>> list = new ArrayList<>();
        try {
            File folder = new File(this.serverWatchDir);
            if (folder.exists() && folder.isDirectory()) {
                File[] files = folder.listFiles(f -> f != null && f.isFile()
                        && isImageFile(f.getName()) && !f.getName().startsWith(ANNOTATED_PREFIX));
                if (files != null && files.length > 0) {
                    Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                    int maxCount = Math.min(files.length, 100);

                    for (int i = 0; i < maxCount; i++) {
                        File f = files[i];
                        Map<String, Object> item = new HashMap<>();
                        item.put("id", f.getName());
                        item.put("fileName", f.getName());
                        item.put("imgUrl", buildWebUrl(f.getName()));
                        item.put("createTime", sdf.format(new Date(f.lastModified())));
                        item.put("fileSize", String.format("%.2f KB", f.length() / 1024.0));
                        item.put("status", "已捕获");

                        Map<String, Object> aiInfo = aiResultCache.get(f.getName());
                        if (aiInfo != null) {
                            item.put("annotatedBase64", aiInfo.get("annotatedBase64"));
                            item.put("aiStatus", aiInfo.get("aiStatus"));
                            item.put("confidence", aiInfo.get("confidence"));
                            item.put("isQualified", aiInfo.get("isQualified"));
                            item.put("defectCount", aiInfo.get("defectCount"));
                        }
                        list.add(item);
                    }
                }
            }
        } catch (Exception e) {
            log.error("扫描图片目录异常:", e);
        }

        map.put("list", list);
        return map;
    }

    /**
     * 单张图片重新检测（同步返回结果）
     */
    public Map<String, Object> detectSingleImage(String fileName) {
        Map<String, Object> result = new HashMap<>();
        if (fileName == null || fileName.trim().isEmpty()) {
            result.put("status", "文件名为空");
            return result;
        }

        String cleanName = new File(fileName.trim()).getName();
        File imageFile = new File(this.serverWatchDir, cleanName);
        if (!imageFile.exists()) {
            result.put("status", "文件不存在");
            return result;
        }

        try {
            Map<String, Object> ai = callAi(imageFile);
            ai.put("status", "识别完成");
            return ai;
        } catch (Exception e) {
            log.error("单张图片检测失败: {}", e.getMessage());
            result.put("status", "识别失败: " + e.getMessage());
            return result;
        }
    }

    // ==================== 图片输出 ====================

    private String buildWebUrl(String fileName) {
        return "/api/cameraWatch/image?name=" + fileName;
    }

    /**
     * 直接输出图片文件流
     */
    public void writeImageStream(Integer id, String name, HttpServletResponse response) {
        try {
            File targetFile = null;

            if (name != null && !name.trim().isEmpty()) {
                String cleanName = new File(name.trim()).getName();
                targetFile = new File(this.serverWatchDir, cleanName);
            } else if (id != null) {
                CameraWatchRecord record = recordService.getById(id);
                if (record != null && record.getStoredName() != null) {
                    targetFile = new File(this.serverWatchDir, record.getStoredName());
                }
            }

            if (targetFile == null || !targetFile.exists()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            String mimeType = URLConnection.guessContentTypeFromName(targetFile.getName());
            if (mimeType == null) {
                mimeType = "image/jpeg";
            }
            response.setContentType(mimeType);
            response.setContentLengthLong(targetFile.length());
            response.setHeader("Cache-Control", "no-cache");

            try (FileInputStream fis = new FileInputStream(targetFile);
                 OutputStream os = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = fis.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                os.flush();
            }
        } catch (Exception e) {
            log.warn("输出相机图片流失败: {}", e.getMessage());
        }
    }

    // ==================== 删除 ====================

    public Result<String> deleteImage(Object idOrName, boolean deleteSourceFile) {
        if (idOrName == null) {
            return Result.fail("图片标识不能为空");
        }

        String fileName = new File(idOrName.toString().trim()).getName();
        try {
            CameraWatchRecord record = recordService.getOne(new LambdaQueryWrapper<CameraWatchRecord>()
                    .eq(CameraWatchRecord::getStoredName, fileName)
                    .last("LIMIT 1"));

            if (deleteSourceFile) {
                File targetFile = new File(this.serverWatchDir, fileName);
                if (targetFile.exists() && targetFile.delete()) {
                    log.info("物理删除图片文件: {}", targetFile.getAbsolutePath());
                }
                File annotatedFile = new File(this.serverWatchDir, ANNOTATED_PREFIX + fileName);
                if (annotatedFile.exists()) {
                    annotatedFile.delete();
                }
            }

            if (record != null) {
                recordService.removeById(record.getId());
            }

            processedFileNames.remove(fileName);
            aiResultCache.remove(fileName);
            return Result.success("图片删除成功");
        } catch (Exception e) {
            log.error("删除图片异常:", e);
            return Result.fail("删除图片失败: " + e.getMessage());
        }
    }

    public Result<String> clearImages(boolean deletePhysical) {
        try {
            if (deletePhysical) {
                File folder = new File(this.serverWatchDir);
                if (folder.exists() && folder.isDirectory()) {
                    File[] files = folder.listFiles(f -> f != null && f.isFile() && isImageFile(f.getName()));
                    if (files != null) {
                        for (File f : files) {
                            f.delete();
                        }
                    }
                }
            }

            recordService.remove(new LambdaQueryWrapper<>());
            processedFileNames.clear();
            aiResultCache.clear();
            return Result.success("已清空图片记录");
        } catch (Exception e) {
            log.error("清空图片异常:", e);
            return Result.fail("清空图片失败: " + e.getMessage());
        }
    }

    // ==================== 服务器目录监听 ====================

    /**
     * 启动/切换服务器存储目录监听（用于直接往目录丢图的场景）
     */
    public synchronized Result<String> startWatch(String customPath) {
        if (customPath != null && !customPath.trim().isEmpty()) {
            this.serverWatchDir = customPath.trim();
        }

        File folder = new File(this.serverWatchDir);
        if (!folder.exists() && !folder.mkdirs()) {
            return Result.fail("目录创建失败: " + this.serverWatchDir);
        }

        stopLocalNioWatch();

        try {
            this.isRunning = true;

            Path path = Paths.get(this.serverWatchDir);
            this.watchService = FileSystems.getDefault().newWatchService();
            path.register(this.watchService,
                    StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY);

            this.executorService = Executors.newSingleThreadExecutor();
            this.executorService.submit(this::listenFolderLoop);

            this.scanExecutorService = Executors.newSingleThreadScheduledExecutor();
            this.scanExecutorService.scheduleWithFixedDelay(this::scanAndDetectImages, 2, 2, TimeUnit.SECONDS);

            log.info("【相机监听服务】已启动，当前目录: {}", this.serverWatchDir);
            return Result.success("监听服务已启动，当前目录：" + this.serverWatchDir);
        } catch (Exception e) {
            log.error("启动目录监听失败:", e);
            this.isRunning = false;
            return Result.fail("启动目录监听失败：" + e.getMessage());
        }
    }

    public synchronized Result<String> stopWatch() {
        this.isRunning = false;
        stopLocalNioWatch();
        log.info("【相机监听服务】已停止");
        return Result.success("监听已停止");
    }

    private void stopLocalNioWatch() {
        if (this.watchService != null) {
            try {
                this.watchService.close();
            } catch (IOException ignored) {
            }
            this.watchService = null;
        }
        if (this.executorService != null) {
            this.executorService.shutdownNow();
            this.executorService = null;
        }
        if (this.scanExecutorService != null) {
            this.scanExecutorService.shutdownNow();
            this.scanExecutorService = null;
        }
    }

    /**
     * 扫描目录中未检测的图片并提交 AI
     */
    private void scanAndDetectImages() {
        if (!isRunning) {
            return;
        }
        try {
            File folder = new File(this.serverWatchDir);
            if (!folder.exists() || !folder.isDirectory()) {
                return;
            }

            File[] files = folder.listFiles(f -> f != null && f.isFile()
                    && isImageFile(f.getName()) && !f.getName().startsWith(ANNOTATED_PREFIX));
            if (files == null || files.length == 0) {
                return;
            }

            for (File file : files) {
                String name = file.getName();
                if (file.length() > 0 && processedFileNames.add(name)) {
                    aiExecutor.submit(() -> {
                        try {
                            Map<String, Object> ai = callAi(file);
                            // 目录扫描的图片可能没有入库记录，直接落带框图
                            String annotatedBase64 = (String) ai.get("annotatedBase64");
                            if (!isBlankBase64(annotatedBase64)) {
                                String data = annotatedBase64.contains(",")
                                        ? annotatedBase64.substring(annotatedBase64.indexOf(",") + 1)
                                        : annotatedBase64;
                                File annotatedFile = new File(file.getParentFile(), ANNOTATED_PREFIX + name);
                                Files.write(annotatedFile.toPath(), Base64.decode(data));
                                processedFileNames.add(annotatedFile.getName());
                            }
                        } catch (Exception e) {
                            log.error("目录图片检测失败: {}, 原因={}", name, e.getMessage());
                        }
                    });
                }
            }
        } catch (Exception e) {
            log.error("扫描目录图片异常:", e);
        }
    }

    private void listenFolderLoop() {
        Path path = Paths.get(this.serverWatchDir);
        while (isRunning) {
            try {
                WatchKey key = watchService.take();
                for (WatchEvent<?> event : key.pollEvents()) {
                    Path fileName = (Path) event.context();
                    String nameStr = fileName.toString();

                    if (isImageFile(nameStr) && !nameStr.startsWith(ANNOTATED_PREFIX)) {
                        Thread.sleep(300);
                        scanAndDetectImages();
                    }
                }
                if (!key.reset()) {
                    break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                if (isRunning) {
                    log.error("目录监听处理异常:", e);
                }
            }
        }
    }

    private boolean isImageFile(String fileName) {
        if (fileName == null) {
            return false;
        }
        String lower = fileName.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".bmp");
    }

    @PreDestroy
    public void cleanup() {
        stopWatch();
        aiExecutor.shutdownNow();
    }
}
