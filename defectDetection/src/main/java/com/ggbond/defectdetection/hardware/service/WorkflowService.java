package com.ggbond.defectdetection.hardware.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AGV + 机械臂协调工作流服务。
 * <p>
 * 流程：
 * 1. AGV 从 1 号站出发 → 移动到 6 号站停止
 * 2. AGV 到站后 → 触发机械臂 7 点位 × 4 张 = 28 次拍照
 * 3. 扫描完成后 → AGV 前往 7 号站
 * 4. AGV 到站 → 流程完成
 */
@Slf4j
@Service
public class WorkflowService {

    @Autowired
    private AgvSerialService agvSerialService;

    @Autowired
    private AuboRobotService auboRobotService;

    /** 工作流状态 */
    public enum WorkflowState {
        IDLE,
        AGV_TO_STATION6,
        SCANNING,
        AGV_TO_STATION7,
        COMPLETED,
        ERROR
    }

    private final AtomicReference<WorkflowState> currentState = new AtomicReference<>(WorkflowState.IDLE);
    private final ExecutorService workflowExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "workflow-executor");
        t.setDaemon(true);
        return t;
    });
    private Future<?> currentWorkflow;

    public WorkflowState getCurrentState() {
        return currentState.get();
    }

    /** 获取状态文本 */
    public Map<String, Object> getStatus() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("state", currentState.get().name());
        data.put("stateText", getStateText(currentState.get()));
        data.put("agvConnected", agvSerialService.isConnected());
        data.put("robotConnected", auboRobotService.isConnected());
        return data;
    }

    private String getStateText(WorkflowState state) {
        switch (state) {
            case IDLE:
                return "空闲，等待启动";
            case AGV_TO_STATION6:
                return "AGV→6号站（等待到站）";
            case SCANNING:
                return "机械臂 28 点位扫描中...";
            case AGV_TO_STATION7:
                return "扫描完成→AGV→7号站";
            case COMPLETED:
                return "流程完成";
            case ERROR:
                return "流程异常";
            default:
                return "未知";
        }
    }

    /**
     * 启动完整工作流。
     */
    public synchronized void startWorkflow(int station6, int station7, int robotDoIndex) {
        if (currentState.get() != WorkflowState.IDLE
                && currentState.get() != WorkflowState.COMPLETED
                && currentState.get() != WorkflowState.ERROR) {
            log.warn("工作流正在运行中，当前状态: {}", currentState.get());
            return;
        }

        currentWorkflow = workflowExecutor.submit(() -> {
            try {
                runWorkflow(station6, station7, robotDoIndex);
            } catch (Exception e) {
                log.error("工作流执行异常: {}", e.getMessage(), e);
                currentState.set(WorkflowState.ERROR);
            }
        });
    }

    /** 使用默认参数启动 */
    public void startWorkflow() {
        startWorkflow(6, 7, 0);
    }

    /**
     * 启动工作流（拍照后留在6号站，不前往7号站）。
     */
    public synchronized void startWorkflowStayAt6(int station6, int robotDoIndex) {
        if (currentState.get() != WorkflowState.IDLE
                && currentState.get() != WorkflowState.COMPLETED
                && currentState.get() != WorkflowState.ERROR) {
            log.warn("工作流正在运行中，当前状态：{}", currentState.get());
            return;
        }

        currentWorkflow = workflowExecutor.submit(() -> {
            try {
                runWorkflowStayAt6(station6, robotDoIndex);
            } catch (Exception e) {
                log.error("工作流执行异常：{}", e.getMessage(), e);
                currentState.set(WorkflowState.ERROR);
            }
        });
    }

    private void runWorkflowStayAt6(int station6, int robotDoIndex) throws Exception {
        log.info("===== 工作流启动（留6号站模式）=====");

        currentState.set(WorkflowState.AGV_TO_STATION6);
        log.info("[步骤1] AGV 前往 {} 号站", station6);
        sendCommandRetry(0x9D, station6, 0x00);

        if (!waitForAgvArrival(station6, 60)) {
            throw new RuntimeException("AGV 未在 60 秒内到达 " + station6 + " 号站");
        }
        log.info("[步骤1] AGV 已到达 {} 号站，准备启动扫描", station6);

        currentState.set(WorkflowState.SCANNING);
        log.info("[步骤2] 开始 28 点位扫描");

        String scanResult = auboRobotService.executeScanPattern(2000, 2000);
        log.info("[步骤2] 扫描完成：{}", scanResult);

        log.info("[步骤3] 拍照完成，AGV 留在 {} 号站", station6);
        currentState.set(WorkflowState.COMPLETED);
        log.info("===== 工作流完成（AGV 留在6号站）=====");
    }

    private void runWorkflow(int station6, int station7, int robotDoIndex) throws Exception {
        log.info("===== 工作流启动 =====");

        currentState.set(WorkflowState.AGV_TO_STATION6);
        log.info("[步骤1] AGV 前往 {} 号站", station6);
        sendCommandRetry(0x9D, station6, 0x00);

        if (!waitForAgvArrival(station6, 60)) {
            throw new RuntimeException("AGV 未在 60 秒内到达 " + station6 + " 号站");
        }
        log.info("[步骤1] AGV 已到达 {} 号站，准备启动扫描", station6);

        currentState.set(WorkflowState.SCANNING);
        log.info("[步骤2] 开始 28 点位扫描");

        String scanResult = auboRobotService.executeScanPattern(2000, 2000);
        log.info("[步骤2] 扫描完成: {}", scanResult);

        currentState.set(WorkflowState.AGV_TO_STATION7);
        log.info("[步骤3] 扫描完成，AGV 前往 {} 号站", station7);
        sendCommandRetry(0x9D, station7, 0x00);

        if (!waitForAgvArrival(station7, 60)) {
            throw new RuntimeException("AGV 未在 60 秒内到达 " + station7 + " 号站");
        }
        log.info("[步骤3] AGV 已到达 {} 号站", station7);

        currentState.set(WorkflowState.COMPLETED);
        log.info("===== 工作流完成 =====");
    }

    private void sendCommandRetry(int sub, int p1, int p2) {
        for (int i = 1; i <= 3; i++) {
            agvSerialService.sendCommand(sub, p1, p2);
            log.info("[AGV] 第{}/3次发送: sub=0x{}, p1={}, p2={}", i,
                    Integer.toHexString(sub), p1, p2);
            if (i < 3) {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    /**
     * 轮询等待 AGV 到站（先确认已离开起始位，避免误判）。
     */
    private boolean waitForAgvArrival(int targetStation, int timeoutSeconds) throws InterruptedException {
        long startTime = System.currentTimeMillis();
        long timeoutMs = timeoutSeconds * 1000L;
        boolean hasLeftStart = false;

        while (System.currentTimeMillis() - startTime < timeoutMs) {
            try {
                Map<String, Object> snapshot = agvSerialService.snapshot();
                if (snapshot != null && snapshot.get("status") != null) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> status = (Map<String, Object>) snapshot.get("status");
                    if (status != null) {
                        Object arriveStop = status.get("arriveStop");
                        Object currentStation = status.get("currentStation");
                        log.debug("AGV 状态: arriveStop={}, currentStation={}, target={}",
                                arriveStop, currentStation, targetStation);

                        if (!hasLeftStart) {
                            if (currentStation instanceof Number
                                    && ((Number) currentStation).intValue() != targetStation) {
                                hasLeftStart = true;
                                log.info("AGV 已离开起始位，当前站={}, 目标站={}", currentStation, targetStation);
                            }
                        }

                        if (hasLeftStart
                                && arriveStop instanceof Number && ((Number) arriveStop).intValue() == 1
                                && currentStation instanceof Number
                                && ((Number) currentStation).intValue() == targetStation) {
                            return true;
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("获取 AGV 状态失败: {}", e.getMessage());
            }
            Thread.sleep(1000);
        }
        log.warn("等待 AGV 到站超时: target={}, hasLeftStart={}", targetStation, hasLeftStart);
        return false;
    }

    /**
     * 停止当前工作流（机械臂 + AGV 同时停止）。
     */
    public synchronized void stopWorkflow() {
        auboRobotService.stopScan();
        log.info("[停止] 机械臂扫描已停止");

        if (currentWorkflow != null) {
            currentWorkflow.cancel(true);
            currentWorkflow = null;
        }

        try {
            agvSerialService.sendCommand(0x87, 0x04, 0x00);
            log.info("[停止] AGV 停止指令已发送");
        } catch (Exception e) {
            log.warn("[停止] AGV 停止指令发送失败: {}", e.getMessage());
        }

        currentState.set(WorkflowState.IDLE);
        log.info("工作流已停止");
    }

    public void resetWorkflow() {
        currentState.set(WorkflowState.IDLE);
        log.info("工作流状态已重置");
    }
}
