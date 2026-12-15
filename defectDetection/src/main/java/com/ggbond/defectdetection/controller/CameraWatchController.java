package com.ggbond.defectdetection.controller;

import com.ggbond.defectdetection.common.Result;
import com.ggbond.defectdetection.pojo.CameraWatchRecord;
import com.ggbond.defectdetection.service.CameraFolderWatchService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 工业相机抓拍图片上传与 AI 检测接口
 * <p>
 * 本地监听脚本上传图片后，图片直接进入实时检测页图片墙目录，并异步触发 AI 检测。
 */
@Slf4j
@RestController
@RequestMapping("/cameraWatch")
public class CameraWatchController {

    @Autowired
    private CameraFolderWatchService cameraFolderWatchService;

    /**
     * 接收本地监听脚本上传的相机图片
     */
    @PostMapping("/upload")
    public Result<CameraWatchRecord> uploadCameraImage(
            @RequestParam("image") MultipartFile image,
            @RequestParam(value = "fileName", required = false) String fileName
    ) {
        return cameraFolderWatchService.saveUploadedImage(image, fileName);
    }

    /**
     * 已完成 AI 检测的记录（实时检测页右侧图谱使用）
     */
    @GetMapping("/detected")
    public Result<List<CameraWatchRecord>> getDetected(
            @RequestParam(value = "limit", defaultValue = "28") int limit
    ) {
        return Result.success("获取成功", cameraFolderWatchService.getDetectedRecords(limit));
    }

    /**
     * 当前状态与目录图片列表
     */
    @GetMapping("/status")
    public Result<Map<String, Object>> getStatus() {
        return Result.success("获取成功", cameraFolderWatchService.getStatusAndImages());
    }

    /**
     * 单张图片重新检测（同时支持 GET 与 POST）
     */
    @RequestMapping(value = "/detect", method = {RequestMethod.GET, RequestMethod.POST})
    public Result<Map<String, Object>> detectSingleImage(
            @RequestParam(value = "fileName", required = false) String fileNameParam,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String fileName = fileNameParam;
        if ((fileName == null || fileName.trim().isEmpty()) && body != null) {
            fileName = body.get("fileName");
        }
        return Result.success("识别完成", cameraFolderWatchService.detectSingleImage(fileName));
    }

    /**
     * 输出相机图片文件流（name 传文件名，优先于 id）
     */
    @GetMapping("/image")
    public void getImageStream(@RequestParam(value = "id", required = false) Integer id,
                               @RequestParam(value = "name", required = false) String name,
                               HttpServletResponse response) {
        cameraFolderWatchService.writeImageStream(id, name, response);
    }

    /**
     * 启动监听 / 切换服务器端存储目录
     */
    @PostMapping("/start")
    public Result<String> startWatch(
            @RequestParam(required = false) String watchPath,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String path = watchPath;
        if ((path == null || path.trim().isEmpty()) && body != null) {
            path = body.get("watchPath");
        }
        return cameraFolderWatchService.startWatch(path);
    }

    /**
     * 停止监听
     */
    @PostMapping("/stop")
    public Result<String> stopWatch() {
        return cameraFolderWatchService.stopWatch();
    }

    /**
     * 删除单张图片
     */
    @PostMapping("/delete")
    public Result<String> deleteImage(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null || !body.containsKey("id")) {
            return Result.fail("参数错误，缺失图片标识");
        }

        Object idObj = body.get("id");
        boolean deleteSourceFile = true;
        if (body.containsKey("deleteSourceFile")) {
            deleteSourceFile = Boolean.parseBoolean(body.get("deleteSourceFile").toString());
        }

        return cameraFolderWatchService.deleteImage(idObj, deleteSourceFile);
    }

    /**
     * 清空图片记录
     */
    @PostMapping("/clear")
    public Result<String> clearList(@RequestParam(defaultValue = "false") boolean deletePhysical) {
        return cameraFolderWatchService.clearImages(deletePhysical);
    }
}
