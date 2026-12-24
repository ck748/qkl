package com.ggbond.defectdetection.hardware.agvdb;



/**
 * 事件写库触发器。首帧必写；之后在这些“事件”发生变化时写一行：
 * <ul>
 *   <li>运动状态：实际速度 0（停止）↔ 非0（前进/后退运行）；</li>
 *   <li>错误码：errorCode 变化（包括 0 ↔ 非0）；</li>
 *   <li>避障：obstacleStop 或 laserObstacle 变化；</li>
 *   <li>电量进入更低等级：≤30%（L4）、≤20%（L3）、≤10%（L2）、≤5%（L1）中
 *       首次进入或恶化到更严重等级。</li>
 * </ul>
 *
 * <p>不按时间触发。匀速运行时速度数值变化、电量恢复/回升、停车期间电量在同一个
 * 低等级内缓慢下降（未跨阈值）不会单独触发新行。</p>
 */
public final class AgvEventGate {

    private boolean initialized;
    private boolean moving;
    private int errorCode;
    private boolean obstacleStop;
    private boolean laserObstacle;
    private int batteryLowLevel;

    public synchronized boolean shouldWrite(AgvState state) {
        boolean currentMoving = state.actualSpeedMh() != 0;
        int currentError = state.errorCode();
        boolean currentObstacle = state.obstacleStop();
        boolean currentLaser = state.laserObstacle();
        int currentBattery = AgvLiveRules.batteryLowLevel(state.batteryPercent());

        boolean triggered;
        if (!initialized) {
            triggered = true;
        } else {
            boolean motionChanged = currentMoving != moving;
            boolean errorChanged = currentError != errorCode;
            boolean avoidanceChanged = currentObstacle != obstacleStop || currentLaser != laserObstacle;
            boolean batteryEnteredLow = currentBattery != 0
                    && (batteryLowLevel == 0 || currentBattery < batteryLowLevel);
            triggered = motionChanged || errorChanged || avoidanceChanged || batteryEnteredLow;
        }

        initialized = true;
        moving = currentMoving;
        errorCode = currentError;
        obstacleStop = currentObstacle;
        laserObstacle = currentLaser;
        batteryLowLevel = currentBattery;
        return triggered;
    }

    public synchronized boolean initialized() {
        return initialized;
    }

    public synchronized boolean moving() {
        return moving;
    }

    public synchronized int errorCode() {
        return errorCode;
    }

    public synchronized boolean obstacleStop() {
        return obstacleStop;
    }

    public synchronized boolean laserObstacle() {
        return laserObstacle;
    }

    public synchronized int batteryLowLevel() {
        return batteryLowLevel;
    }
}
