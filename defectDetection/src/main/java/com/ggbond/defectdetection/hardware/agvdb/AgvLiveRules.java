package com.ggbond.defectdetection.hardware.agvdb;




import java.util.ArrayList;
import java.util.List;

/**
 * 把 XBOT-AGV 0x25 状态帧映射到《硬件告警分级样例库》的 L0–L4 字段。
 *
 * <p>只使用已批准 AGV 规则中<b>能由该协议直接取值</b>的规则：
 * 电量规则 R201–R204。标准中的导航偏差、障碍物距离、通信丢失、急停、碰撞
 * 在 0x25 状态帧里没有对应值，因此不伪造；错误码、避障停止、激光避障等
 * 标志单独放在扩展列中。出现这些未映射异常时，alarm_level 留空、alarm_name
 * 写“未判定”，避免把异常误报成 L0 正常。</p>
 */
public final class AgvLiveRules {

    private AgvLiveRules() {
    }

    public record Classification(
            Integer alarmLevel,
            String alarmName,
            Integer ruleId,
            String sampleType,
            String anomalyType,
            String description,
            String basis) {
    }

    public static Classification classify(AgvState state) {
        int battery = state.batteryPercent();
        boolean batteryValid = battery >= 0 && battery <= 100;

        Integer batteryLevel = null;
        Integer batteryRuleId = null;
        String batteryAnomaly = null;
        String batteryRuleText = null;
        if (batteryValid) {
            int level = batteryLowLevel(battery);
            switch (level) {
                case 1 -> {
                    batteryLevel = 1;
                    batteryRuleId = 204;
                    batteryAnomaly = "电量极低";
                    batteryRuleText = "电量 ≤5%，随时可能断电/深度放电";
                }
                case 2 -> {
                    batteryLevel = 2;
                    batteryRuleId = 203;
                    batteryAnomaly = "电量严重不足";
                    batteryRuleText = "电量 ≤10%，立即停止任务并充电";
                }
                case 3 -> {
                    batteryLevel = 3;
                    batteryRuleId = 202;
                    batteryAnomaly = "电量不足";
                    batteryRuleText = "电量 ≤20%，建议 30 分钟内充电";
                }
                case 4 -> {
                    batteryLevel = 4;
                    batteryRuleId = 201;
                    batteryAnomaly = "电量偏低";
                    batteryRuleText = "电量 ≤30%，提示安排充电";
                }
                default -> {
                    // >30%：正常
                }
            }
        }

        List<String> unmapped = new ArrayList<>();
        if (!batteryValid) {
            unmapped.add("电量读数无效(" + battery + ")");
        }
        if (state.errorCode() != 0) {
            unmapped.add("设备错误码 " + state.errorCode());
        }
        if (state.obstacleStop()) {
            unmapped.add("避障停止");
        }
        if (state.laserObstacle()) {
            unmapped.add("激光避障");
        }

        boolean abnormal = !unmapped.isEmpty() || batteryLevel != null;
        String sampleType = abnormal ? "异常" : "标准";

        Integer alarmLevel;
        String alarmName;
        Integer ruleId;
        if (!unmapped.isEmpty()) {
            // 有未映射异常时不猜等级；rule_id 用 0 表示“无已批准规则”，避免空值。
            alarmLevel = null;
            alarmName = "未判定";
            ruleId = 0;
        } else if (batteryLevel != null) {
            alarmLevel = batteryLevel;
            alarmName = levelName(batteryLevel);
            ruleId = batteryRuleId;
        } else {
            alarmLevel = 0;
            alarmName = "正常";
            ruleId = 0;
        }

        List<String> anomalyParts = new ArrayList<>();
        if (batteryLevel != null) {
            anomalyParts.add(batteryAnomaly);
        }
        anomalyParts.addAll(unmapped);
        String anomalyType = anomalyParts.isEmpty()
                ? "无异常"
                : truncate(String.join("；", anomalyParts), 64);

        StringBuilder description = new StringBuilder(state.toSummary());
        if (state.errorCode() != 0) {
            description.append("；错误说明：").append(FaultCodes.describe(state.errorCode()));
        }
        if (batteryLevel != null) {
            description.append("；电量规则 ").append(batteryRuleId).append("：").append(batteryRuleText);
        }
        if (!unmapped.isEmpty()) {
            description.append("；未映射异常标志：").append(String.join("、", unmapped))
                    .append("（alarm_level 留空待判定）");
        }

        StringBuilder basis = new StringBuilder("Xbot-AGV 0x25 状态帧");
        if (batteryLevel != null) {
            if (unmapped.isEmpty()) {
                basis.append("；触发规则 ").append(batteryRuleId)
                        .append("（").append(batteryRuleText).append("，来源 S17）");
            } else {
                basis.append("；电量满足规则 ").append(batteryRuleId)
                        .append("（").append(batteryRuleText).append("，来源 S17），但存在未映射异常，alarm_level 留空");
            }
        }
        if (!unmapped.isEmpty()) {
            basis.append("；").append(String.join("、", unmapped))
                    .append(" 未映射到已批准 AGV 规则（201–214），需扩展规则后判定");
        } else if (batteryLevel == null) {
            basis.append("；无已批准 AGV 规则命中");
        }
        basis.append("；0x25 未提供的标准量按正常基线填充（非实测）");

        return new Classification(alarmLevel, alarmName, ruleId, sampleType,
                anomalyType, description.toString(), basis.toString());
    }

    /** 与标准 task_status 相近的运行状态；错误码优先于停止标志。 */
    public static String taskStatus(AgvState state) {
        if (state.errorCode() != 0) {
            return "fault";
        }
        if (state.paused()) {
            return "paused";
        }
        if (state.stopFlag()) {
            return "stopped";
        }
        return "running";
    }

    /**
     * 电量所处的告警等级：0 正常，1 紧急(≤5%)，2 严重(≤10%)，3 一般(≤20%)，4 提示(≤30%)。
     * 电量读数无效（<0 或 >100）返回 0。
     */
    public static int batteryLowLevel(int battery) {
        if (battery < 0 || battery > 100) {
            return 0;
        }
        if (battery <= 5) {
            return 1;
        }
        if (battery <= 10) {
            return 2;
        }
        if (battery <= 20) {
            return 3;
        }
        if (battery <= 30) {
            return 4;
        }
        return 0;
    }

    public static String levelName(int level) {
        return switch (level) {
            case 0 -> "正常";
            case 1 -> "紧急";
            case 2 -> "严重";
            case 3 -> "一般";
            case 4 -> "提示";
            default -> "未知(" + level + ")";
        };
    }

    private static String truncate(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, maxChars);
    }
}
