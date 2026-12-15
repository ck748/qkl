package com.ggbond.defectdetection.hardware.controller;

import lombok.extern.slf4j.Slf4j;
import com.ggbond.defectdetection.common.Result;
import com.ggbond.defectdetection.hardware.service.VmCameraTriggerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * VM 相机触发控制接口。
 */
@RestController
@RequestMapping("/vmCamera")
@Slf4j
public class VmCameraController {

    @Autowired
    private VmCameraTriggerService vmCameraTriggerService;

    @PostMapping("/start")
    public Result start() {
        try {
            vmCameraTriggerService.startListening();
            return Result.success("VM TCP Server 已启动，端口: " + vmCameraTriggerService.getTcpPort());
        } catch (Exception e) {
            log.error("启动 VM TCP Server 失败: {}", e.getMessage(), e);
            return Result.fail("启动失败: " + e.getMessage());
        }
    }

    @PostMapping("/stop")
    public Result stop() {
        try {
            vmCameraTriggerService.stopListening();
            return Result.success("VM TCP Server 已停止");
        } catch (Exception e) {
            log.error("停止 VM TCP Server 失败: {}", e.getMessage(), e);
            return Result.fail("停止失败: " + e.getMessage());
        }
    }

    @PostMapping("/trigger")
    public Result trigger(@RequestBody(required = false) Map<String, Object> body) {
        int timeout = 5000;
        if (body != null && body.containsKey("timeout")) {
            timeout = Integer.parseInt(String.valueOf(body.get("timeout")));
        }

        boolean ok = vmCameraTriggerService.triggerCapture(timeout);
        return ok ? Result.success("拍照指令触发成功") : Result.fail("拍照触发失败：请确认 VisionMaster 通信连接正常");
    }

    @GetMapping("/status")
    public Result status() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("listening", vmCameraTriggerService.isListening());
        data.put("connected", vmCameraTriggerService.isConnected());
        data.put("port", vmCameraTriggerService.getTcpPort());
        return Result.success("查询成功", data);
    }
}
