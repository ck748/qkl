package com.ggbond.defectdetection.hardware.controller;

import lombok.extern.slf4j.Slf4j;
import com.ggbond.defectdetection.common.Result;
import com.ggbond.defectdetection.hardware.service.WorkflowService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AGV + 机械臂协调工作流控制接口。
 */
@RestController
@RequestMapping("/workflow")
@Slf4j
public class WorkflowController {

    @Autowired
    private WorkflowService workflowService;

    @GetMapping("/status")
    public Result status() {
        return Result.success("查询成功", workflowService.getStatus());
    }

    /**
     * 启动工作流。
     * 可选参数：station6、station7、robotDoIndex、stayAtStation6。
     */
    @PostMapping("/start")
    public Result start(@RequestBody(required = false) Map<String, Object> body) {
        try {
            int station6 = body != null && body.containsKey("station6")
                    ? Integer.parseInt(String.valueOf(body.get("station6"))) : 6;
            int station7 = body != null && body.containsKey("station7")
                    ? Integer.parseInt(String.valueOf(body.get("station7"))) : 7;
            int robotDoIndex = body != null && body.containsKey("robotDoIndex")
                    ? Integer.parseInt(String.valueOf(body.get("robotDoIndex"))) : 0;
            boolean stayAtStation6 = body != null
                    && Boolean.parseBoolean(String.valueOf(body.get("stayAtStation6")));

            if (stayAtStation6) {
                workflowService.startWorkflowStayAt6(station6, robotDoIndex);
                return Result.success("工作流已启动（拍照后留6号站）");
            } else {
                workflowService.startWorkflow(station6, station7, robotDoIndex);
                return Result.success("工作流已启动");
            }
        } catch (Exception e) {
            log.error("启动工作流失败：{}", e.getMessage(), e);
            return Result.fail("启动失败：" + e.getMessage());
        }
    }

    @PostMapping("/stop")
    public Result stop() {
        workflowService.stopWorkflow();
        return Result.success("工作流已停止");
    }

    @PostMapping("/reset")
    public Result reset() {
        workflowService.resetWorkflow();
        return Result.success("工作流已重置");
    }
}
