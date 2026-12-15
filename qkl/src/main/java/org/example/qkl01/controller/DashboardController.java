package org.example.qkl01.controller;

import lombok.extern.slf4j.Slf4j;
import org.example.qkl01.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 实时检测页 - 待检工件图片墙。
 * <p>
 * 图片由工业相机（VisionMaster）或外部检测服务写入 detection.image.dir，
 * 页面通过 /dashboard/local-images 轮询文件名，再经 /annotation/files/{filename} 读取图片。
 */
@RestController
@RequestMapping("/dashboard")
@Slf4j
public class DashboardController {

    @Value("${detection.image.dir:./detectPicture/2}")
    private String imageDir;

    @Value("${detection.image.max:28}")
    private int maxImages;

    private final long startTime = System.currentTimeMillis();

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(getImagePath());
            log.info("[Dashboard] 检测图片目录: {}", getImagePath());
        } catch (IOException e) {
            log.warn("[Dashboard] 创建检测图片目录失败: {}", e.getMessage());
        }
    }

    /**
     * 返回目录下最新的图片文件名列表，前端拼接为 /api/annotation/files/{filename}。
     */
    @GetMapping("/local-images")
    public Result<List<String>> getLocalImages() {
        List<String> names = new ArrayList<>();
        File dir = getImagePath().toFile();
        if (!dir.exists() || !dir.isDirectory()) {
            return Result.success("目录不存在", names);
        }

        File[] files = dir.listFiles((d, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                    || lower.endsWith(".png") || lower.endsWith(".bmp");
        });
        if (files != null) {
            Arrays.sort(files, (f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));
            int limit = Math.min(files.length, Math.max(maxImages, 1));
            for (int i = 0; i < limit; i++) {
                names.add(files[i].getName());
            }
        }
        return Result.success("获取成功", names);
    }

    /**
     * 实时检测页的统计信息。当前阶段只返回运行时长等基础数据，
     * 缺陷总数、缺陷率等留给外部 AI 结果接口回填。
     */
    @GetMapping("/data")
    public Result<Map<String, Object>> getDashboardData() {
        Map<String, Object> data = new HashMap<>();
        data.put("imgBase64", "");
        data.put("defections", new ArrayList<>());
        data.put("defectionsSum", 0);
        data.put("runTime", (int) ((System.currentTimeMillis() - startTime) / 1000));
        data.put("defectRate", 0.0);
        data.put("highestOccurrenceDefect", "无");
        data.put("latestOperations", new ArrayList<>());
        data.put("qwenAdvice", null);
        return Result.success("成功", data);
    }

    /**
     * 预留：外部相机/采集程序把图片上传到图片墙。
     */
    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return Result.fail("上传文件为空");
        }
        String original = file.getOriginalFilename();
        if (original == null || original.trim().isEmpty()) {
            return Result.fail("文件名为空");
        }
        String filename = Paths.get(original).getFileName().toString();
        String lower = filename.toLowerCase();
        if (!(lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".bmp"))) {
            return Result.fail("仅支持 jpg/jpeg/png/bmp 图片");
        }

        try {
            Path dir = getImagePath();
            Files.createDirectories(dir);
            Path target = dir.resolve(filename).normalize();
            if (!target.startsWith(dir)) {
                return Result.fail("非法文件名");
            }
            if (Files.exists(target)) {
                filename = System.currentTimeMillis() + "_" + filename;
                target = dir.resolve(filename);
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return Result.success("上传成功", filename);
        } catch (IOException e) {
            log.error("保存检测图片失败: {}", e.getMessage(), e);
            return Result.fail("保存失败: " + e.getMessage());
        }
    }

    private Path getImagePath() {
        return Paths.get(imageDir).toAbsolutePath().normalize();
    }
}
