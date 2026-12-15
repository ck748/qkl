package com.ggbond.defectdetection.hardware.service;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 机械臂目标角度服务。
 * <p>
 * 由于 AUBO 控制器未开放实时数据接口，改为显示最后发送的目标关节角度。
 */
@Slf4j
@Service
public class AuboRealtimeService {

    @Autowired
    private AuboRobotService auboRobotService;

    /** 连接状态（只要机械臂连接就为 true） */
    @Getter
    private final java.util.concurrent.atomic.AtomicBoolean connected =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    /** 最后更新时间戳 */
    @Getter
    private volatile long lastUpdateTime = 0;

    public double[] getJointAngles() {
        return auboRobotService.getLastTargetAngles();
    }

    public double[] getJointAnglesDeg() {
        return auboRobotService.getLastTargetAnglesDeg();
    }

    public void start() {
        if (auboRobotService.isConnected()) {
            connected.set(true);
            lastUpdateTime = System.currentTimeMillis();
            log.info("[AUBO-RT] 目标角度服务已启动");
        } else {
            connected.set(false);
            log.warn("[AUBO-RT] 机械臂未连接，无法启动");
        }
    }

    public void stop() {
        connected.set(false);
        log.info("[AUBO-RT] 目标角度服务已停止");
    }
}
