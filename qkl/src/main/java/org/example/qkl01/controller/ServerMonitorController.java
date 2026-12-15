package org.example.qkl01.controller;

import lombok.extern.slf4j.Slf4j;
import org.example.qkl01.common.Result;
import org.example.qkl01.pojo.SystemMonitorVO;
import org.example.qkl01.service.ServerMonitorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设备管理页 - 服务器实时监控数据。
 */
@RestController
@RequestMapping("/server/monitor")
@Slf4j
public class ServerMonitorController {

    @Autowired
    private ServerMonitorService serverMonitorService;

    @GetMapping("/info")
    public Result<SystemMonitorVO> getSystemMonitorInfo() {
        SystemMonitorVO monitorData = serverMonitorService.getSystemMonitorData();
        if (monitorData != null) {
            return Result.success("获取服务器监控数据成功", monitorData);
        }
        return Result.fail("获取服务器监控数据失败");
    }
}
