package com.ggbond.defectdetection.hardware.agvdb;

import java.util.HashMap;
import java.util.Map;

/** 说明书第 16–17 页的故障代码 → 中文说明。 */
public final class FaultCodes {

    private static final Map<Integer, String> BASIC = new HashMap<>();
    private static final Map<Integer, String> MOTOR = new HashMap<>();

    static {
        BASIC.put(2, "通信失败，请检查蓝牙模块和电控连线（可连续开关机 2 次）");
        BASIC.put(9, "CPU 初始化异常，需检测主控板");
        BASIC.put(10, "蓝牙板通信故障");
        BASIC.put(11, "左侧电机电流传感器异常，需检测主控板");
        BASIC.put(12, "左侧电机电流传感器异常，需检测主控板");
        BASIC.put(13, "左侧电机电流传感器异常，需检测主控板");
        BASIC.put(14, "右侧电机电流传感器异常，需检测主控板");
        BASIC.put(15, "右侧电机电流传感器异常，需检测主控板");
        BASIC.put(16, "右侧电机电流传感器异常，需检测主控板");
        BASIC.put(17, "通信错误（电机到主板）");
        BASIC.put(18, "通信错误（主板到电机）");
        BASIC.put(19, "主板未收到前磁导数据，检查前磁导接线或拨码开关");
        BASIC.put(21, "主板未收到后磁导数据，检查前磁导接线或拨码开关");
        BASIC.put(25, "电控未收到蓝牙面板数据，检查蓝牙模块与电控连线");
        BASIC.put(26, "驱动电压异常，检查主控板与电池电压");
        BASIC.put(29, "CPU 初始化异常，需检测主控板");
        BASIC.put(34, "陀螺仪数据故障，需重新姿态校准");
        BASIC.put(35, "陀螺仪初始化异常，请检测主控板");
        BASIC.put(36, "左侧电机霍尔传感器异常，检查电机接线或更换电机");
        BASIC.put(37, "减速线太多");
        BASIC.put(39, "右侧电机霍尔传感器异常，检查电机接线或更换电机");
        BASIC.put(40, "升级平台错误");
        BASIC.put(61, "出轨");
        BASIC.put(62, "站点数过多（单线/环线 <120，分岔路线 <180）");
        BASIC.put(63, "学习错误");
        BASIC.put(64, "堵转");
        BASIC.put(65, "悬空");
        BASIC.put(66, "车辆大幅度左右摇摆或旋转");
        BASIC.put(67, "陀螺仪旋转角速度数据异常");
        BASIC.put(68, "陀螺仪判断到旋转速度过大");
        BASIC.put(69, "两个电机转速差过大");
        BASIC.put(70, "两个电机反方向转动");
        BASIC.put(71, "电机霍尔异常");
        BASIC.put(72, "无法读取陀螺仪数据");
        BASIC.put(73, "电机计数错误");
        BASIC.put(74, "电机不匹配");
        BASIC.put(75, "RFID 卡号不连贯（漏卡）");
        BASIC.put(77, "AGV 找不到目标站点");
        BASIC.put(78, "未读取到 RFID 卡");
        BASIC.put(79, "伺服驱动器霍尔计数值错误");
        BASIC.put(80, "BMS 错误");

        MOTOR.put(3, "预区错误");
        MOTOR.put(6, "相电流采样超过硬件设定范围");
        MOTOR.put(9, "电机温度过高");
        MOTOR.put(11, "MOS 温度过高");
        MOTOR.put(16, "制动电阻配置错误");
        MOTOR.put(17, "系统错误");
        MOTOR.put(19, "电角度计算错误");
        MOTOR.put(21, "速度计算错误");
        MOTOR.put(41, "过速");
        MOTOR.put(62, "测量时发现编码器与设置不符");
        MOTOR.put(63, "测量时编码器方向不对");
        MOTOR.put(64, "没有对应的编码器类型");
        MOTOR.put(65, "HALL 为 0 或 7");
        MOTOR.put(66, "没有 Z 信号");
        MOTOR.put(71, "HALL 反馈顺序不对");
        MOTOR.put(91, "低压");
        MOTOR.put(92, "过压");
        MOTOR.put(94, "软件过流");
    }

    private FaultCodes() {
    }

    public static String describe(int code) {
        if (code == 0) {
            return "无故障";
        }
        String direct = BASIC.get(code);
        if (direct != null) {
            return direct;
        }
        if (code >= 200 && code < 400) {
            int base = code % 100;
            String motor = MOTOR.get(base);
            if (motor != null) {
                return (code / 100 == 2 ? "左电机：" : "右电机：") + motor;
            }
        }
        return "未知故障代码 " + code + "（请查说明书故障代码表）";
    }
}
