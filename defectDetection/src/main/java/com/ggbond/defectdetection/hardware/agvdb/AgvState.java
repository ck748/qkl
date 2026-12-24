package com.ggbond.defectdetection.hardware.agvdb;


/**
 * 小车 0x25 状态上报帧的解析结果。
 *
 * <p>字段偏移来自协议第 2 页状态表 / 第 5 页帧结构图：
 * 4 本机ID、5 电量、6-7 设置速度、8 停止、9 避障停止、10 到站停止、
 * 11 指令停止、12-13 实时速度、14 当前站点、15 目标站点、16 错误代码、
 * 17 最大站点数、18 工作模式、19 外接传感器、20-23 距离定位、
 * 24 是否暂停、25 车头车尾、26 激光光眼、27 举升状态、28 上装状态。</p>
 *
 * <p>实时速度单位为 m/h，有符号：前进为正、后退为负；标准速度字段 {@code speed_mps}
 * 用其绝对值。</p>
 */
public record AgvState(
        long receivedAtMs,
        int carId,
        int batteryPercent,
        int configuredSpeedMh,
        boolean stopFlag,
        boolean obstacleStop,
        boolean arrivalStop,
        boolean commandStop,
        int actualSpeedMh,
        int currentStation,
        int targetStation,
        int errorCode,
        int maxStations,
        int workMode,
        int externalSensor,
        long distanceRaw,
        double distanceCmEstimated,
        boolean paused,
        int headTailMarker,
        int laserSensorRaw,
        boolean laserObstacle,
        int liftStatus,
        int attachmentStatus) {

    public double configuredSpeedKmh() {
        return round3(configuredSpeedMh / 1000.0);
    }

    public double actualSpeedKmh() {
        return round3(actualSpeedMh / 1000.0);
    }

    /** 标准 speed_mps 口径：速度大小（m/s），倒车也取正值。 */
    public double actualSpeedMps() {
        return round3(Math.abs(actualSpeedMh) / 3600.0);
    }

    public boolean moving() {
        return !stopFlag && actualSpeedMh != 0;
    }

    public String stopReason() {
        if (paused) {
            return "上位机暂停";
        }
        if (obstacleStop) {
            return "避障停止";
        }
        if (arrivalStop) {
            return "到站停止";
        }
        if (commandStop) {
            return "上位机指令/车身按键停止";
        }
        return stopFlag ? "停止" : "运行";
    }

    public String workModeText() {
        return switch (workMode) {
            case 0 -> "普通模式";
            case 1 -> "多站点编辑";
            case 2 -> "多站点召唤（遥控）";
            default -> "未知模式(" + workMode + ")";
        };
    }

    public String headTailText() {
        return switch (headTailMarker) {
            case 1 -> "车头（带仪表显示屏）为前进方向";
            case 0xFF -> "车尾为前进方向";
            case 0 -> "未确定";
            default -> "未知(" + headTailMarker + ")";
        };
    }

    public String liftStatusText() {
        return switch (liftStatus) {
            case 0 -> "未到位/无动作";
            case 1 -> "上升到位";
            case 2 -> "下降到位";
            default -> "未知(" + liftStatus + ")";
        };
    }

    public String errorText() {
        return FaultCodes.describe(errorCode);
    }

    public void toJson(JsonWriter w) {
        w.beginObject();
        w.field("receivedAtMs", receivedAtMs);
        w.field("carId", carId);
        w.field("batteryPercent", batteryPercent);
        w.field("configuredSpeedMh", configuredSpeedMh);
        w.field("configuredSpeedKmh", configuredSpeedKmh());
        w.field("actualSpeedMh", actualSpeedMh);
        w.field("actualSpeedKmh", actualSpeedKmh());
        w.field("actualSpeedMps", actualSpeedMps());
        w.field("moving", moving());
        w.field("stopFlag", stopFlag);
        w.field("obstacleStop", obstacleStop);
        w.field("arrivalStop", arrivalStop);
        w.field("commandStop", commandStop);
        w.field("paused", paused);
        w.field("stopReason", stopReason());
        w.field("currentStation", currentStation);
        w.field("targetStation", targetStation);
        w.field("maxStations", maxStations);
        w.field("workMode", workMode);
        w.field("workModeText", workModeText());
        w.field("errorCode", errorCode);
        w.field("errorText", errorText());
        w.field("externalSensor", externalSensor);
        w.field("distanceRaw", distanceRaw);
        w.field("distanceCmEstimated", distanceCmEstimated);
        w.field("headTailMarker", headTailMarker);
        w.field("headTailText", headTailText());
        w.field("laserSensorRaw", laserSensorRaw);
        w.field("laserObstacle", laserObstacle);
        w.field("liftStatus", liftStatus);
        w.field("liftStatusText", liftStatusText());
        w.field("attachmentStatus", attachmentStatus);
        w.endObject();
    }

    public String toJsonString() {
        JsonWriter w = new JsonWriter(768);
        toJson(w);
        return w.toString();
    }

    public String toSummary() {
        return "car=" + carId
                + " battery=" + batteryPercent + "%"
                + " speed=" + actualSpeedMh + "/" + configuredSpeedMh + "m/h"
                + " station=" + currentStation + "->" + targetStation
                + " mode=" + workModeText()
                + " state=" + stopReason()
                + " error=" + errorCode + (errorCode == 0 ? "" : "(" + errorText() + ")");
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
