package com.ggbond.defectdetection.hardware.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AUBO 机械臂通信服务（方案A：TCP 发送 Lua 脚本到 30002 端口）。
 * <p>
 * 协议说明：
 * - 端口 30002：SCRIPT 协议，发送 Lua 脚本字符串，以 \r\n\r\n 结尾
 * - 端口 30004：RPC 协议（JSON-RPC 2.0），后续方案B使用
 * - 端口 30010：RTDE 协议，实时数据订阅
 */
@Slf4j
@Service
public class AuboRobotService {

    @Value("${aubo.host:192.168.1.6}")
    private String defaultHost;

    @Value("${aubo.script-port:30002}")
    private int scriptPort;

    private volatile Socket scriptSocket;
    private volatile OutputStream scriptOut;
    private final AtomicBoolean connected = new AtomicBoolean(false);

    /** 最后发送的目标关节角度（弧度），6 轴 */
    private volatile double[] lastTargetAngles = new double[6];

    public double[] getLastTargetAngles() {
        return lastTargetAngles.clone();
    }

    public double[] getLastTargetAnglesDeg() {
        double[] deg = new double[6];
        for (int i = 0; i < 6; i++) deg[i] = Math.toDegrees(lastTargetAngles[i]);
        return deg;
    }

    /**
     * Spring Boot 启动时自动连接机械臂
     */
    @PostConstruct
    public void autoConnect() {
        log.info("[AUBO] Spring Boot 启动，尝试自动连接机械臂 {}:{}", defaultHost, scriptPort);
        new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException ignored) {
            }
            if (connect()) {
                log.info("[AUBO] 自动连接成功");
            } else {
                log.warn("[AUBO] 自动连接失败，请手动调用 POST /aubo/connect");
            }
        }, "aubo-auto-connect").start();
    }

    /**
     * 连接到机械臂控制器的 SCRIPT 端口（30002）
     */
    public synchronized boolean connect() {
        return connect(defaultHost, scriptPort);
    }

    public synchronized boolean connect(String host, int port) {
        try {
            disconnect();
            scriptSocket = new Socket(host, port);
            scriptSocket.setSoTimeout(5000);
            scriptOut = scriptSocket.getOutputStream();
            connected.set(true);
            log.info("AUBO 机械臂已连接: {}:{}", host, port);
            return true;
        } catch (Exception e) {
            log.error("AUBO 机械臂连接失败: {}:{}", host, port, e);
            connected.set(false);
            return false;
        }
    }

    /**
     * 断开连接
     */
    public synchronized void disconnect() {
        connected.set(false);
        try {
            if (scriptOut != null) scriptOut.close();
        } catch (Exception ignored) {
        }
        try {
            if (scriptSocket != null) scriptSocket.close();
        } catch (Exception ignored) {
        }
        scriptOut = null;
        scriptSocket = null;
        log.info("AUBO 机械臂已断开");
    }

    public boolean isConnected() {
        return connected.get() && scriptSocket != null && scriptSocket.isConnected();
    }

    /**
     * 发送 Lua 脚本到控制器，脚本必须以 \r\n\r\n 结尾。
     */
    public synchronized boolean sendScript(String luaScript) {
        if (!isConnected()) {
            log.warn("AUBO 机械臂未连接，无法发送脚本");
            return false;
        }
        try {
            String payload = luaScript.endsWith("\r\n\r\n") ? luaScript : luaScript + "\r\n\r\n";
            scriptOut.write(payload.getBytes(StandardCharsets.UTF_8));
            scriptOut.flush();
            log.info("AUBO 脚本已发送, 长度: {}", payload.length());
            return true;
        } catch (Exception e) {
            log.error("AUBO 脚本发送失败: {}", e.getMessage(), e);
            connected.set(false);
            return false;
        }
    }

    /**
     * 发送 Lua 脚本并读取响应（用于查询类脚本）。
     */
    public synchronized String sendScriptWithResponse(String luaScript, int timeoutMs) {
        if (!isConnected()) return null;
        try {
            String payload = luaScript.endsWith("\r\n\r\n") ? luaScript : luaScript + "\r\n\r\n";
            scriptOut.write(payload.getBytes(StandardCharsets.UTF_8));
            scriptOut.flush();

            scriptSocket.setSoTimeout(timeoutMs);
            InputStream in = scriptSocket.getInputStream();
            byte[] buf = new byte[4096];
            StringBuilder sb = new StringBuilder();
            long start = System.currentTimeMillis();
            while (System.currentTimeMillis() - start < timeoutMs) {
                if (in.available() > 0) {
                    int len = in.read(buf);
                    if (len > 0) {
                        sb.append(new String(buf, 0, len, StandardCharsets.UTF_8));
                        String resp = sb.toString();
                        if (resp.contains("\"event\"")) break;
                    }
                }
                Thread.sleep(50);
            }
            return sb.length() > 0 ? sb.toString() : null;
        } catch (Exception e) {
            log.debug("AUBO 脚本查询失败: {}", e.getMessage());
            return null;
        }
    }

    // ==================== 7 个示教点位（单位：度） ====================

    /**
     * 7 个扫描点位，从左到右 (P1~P7)，每个点位连续拍 4 张，间隔 0.2 秒。
     */
    private static final double[][] SCAN_POSITIONS = {
            {47.18, 19.35, -103.00, -31.83, -90.64, -40.92},  // P1
            {61.63, 11.76, -113.88, -34.98, -90.49, -26.47},  // P2
            {73.79, 9.95, -116.62, -35.83, -90.34, -14.31},   // P3
            {86.62, 11.29, -115.45, -35.93, -90.16, -1.48},   // P4
            {99.83, 15.80, -110.05, -35.02, -89.97, 11.73},   // P5
            {110.71, 22.20, -101.40, -32.79, -89.82, 22.61},  // P6
            {120.96, 31.40, -87.47, -28.11, -89.68, 32.85},   // P7
    };

    /** 扫描运行状态 */
    private volatile boolean scanning = false;
    private volatile boolean scanStopped = false;

    @Autowired(required = false)
    private VmCameraTriggerService vmCameraTriggerService;

    /** 是否使用 VM 握手模式（VM 未连接时降级为固定等待） */
    private boolean useVmHandshake = false;

    // ==================== 常用 Lua 脚本封装 ====================

    /**
     * 设置数字输出 DO（通用 I/O）。
     */
    public boolean setDO(int index, boolean value) {
        String script = String.format(
                "return function(api)\n" +
                        "    local _ENV = require('aubo').sched.select_robot(1)\n" +
                        "    setDO(%d, %s)\n" +
                        "end",
                index, value ? "true" : "false"
        );
        return sendScript(script);
    }

    /**
     * 设置数字输出 DO（安全 I/O / 可配置 I/O）。
     */
    public boolean setDigitalOutput(String prefix, int index, boolean value) {
        String script = String.format(
                "return function(api)\n" +
                        "    local _ENV = require('aubo').sched.select_robot(1)\n" +
                        "    set%s(%d, %s)\n" +
                        "end",
                prefix, index, value ? "true" : "false"
        );
        return sendScript(script);
    }

    /**
     * 关节运动到指定角度。
     */
    public boolean moveJoint(double[] jointAngles, double velocity, double acceleration) {
        System.arraycopy(jointAngles, 0, lastTargetAngles, 0, 6);

        StringBuilder sb = new StringBuilder();
        sb.append("return function(api)\n");
        sb.append("    local _ENV = require('aubo').sched.select_robot(1)\n");
        sb.append("    local target = {");
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(", ");
            sb.append(jointAngles[i]);
        }
        sb.append("}\n");
        sb.append(String.format("    moveJoint(target, %.4f, %.4f, 0.0, 0)\n", velocity, acceleration));
        sb.append("end");
        return sendScript(sb.toString());
    }

    /**
     * 关节运动（度数版本，内部自动转弧度）。
     */
    public boolean moveJointDeg(double[] jointAnglesDeg, double velocity, double acceleration) {
        double[] radians = new double[6];
        for (int i = 0; i < 6; i++) {
            radians[i] = Math.toRadians(jointAnglesDeg[i]);
        }
        return moveJoint(radians, velocity, acceleration);
    }

    /**
     * 直线运动到指定位姿。
     */
    public boolean moveLine(double[] pose, double velocity, double acceleration) {
        StringBuilder sb = new StringBuilder();
        sb.append("return function(api)\n");
        sb.append("    local _ENV = require('aubo').sched.select_robot(1)\n");
        sb.append("    local target = {");
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(", ");
            sb.append(pose[i]);
        }
        sb.append("}\n");
        sb.append(String.format("    moveLine(target, %.4f, %.4f, 0.0, 0)\n", velocity, acceleration));
        sb.append("end");
        return sendScript(sb.toString());
    }

    /**
     * 设置速度比例（0.0 ~ 1.0）。
     */
    public boolean setSpeedFraction(double fraction) {
        String script = String.format(
                "return function(api)\n" +
                        "    local _ENV = require('aubo').sched.select_robot(1)\n" +
                        "    setSpeedFraction(%.2f)\n" +
                        "end", fraction
        );
        return sendScript(script);
    }

    /**
     * 停止机器人运动。
     */
    public boolean stopMotion() {
        String script =
                "return function(api)\n" +
                        "    local _ENV = require('aubo').sched.select_robot(1)\n" +
                        "    stopMotion()\n" +
                        "end";
        return sendScript(script);
    }

    /**
     * 等待数字输入 DI 信号。
     */
    public boolean waitDI(int index, boolean value, int timeout) {
        String script = String.format(
                "return function(api)\n" +
                        "    local _ENV = require('aubo').sched.select_robot(1)\n" +
                        "    waitDI(%d, %s, %d)\n" +
                        "end",
                index, value ? "true" : "false", timeout
        );
        return sendScript(script);
    }

    // ==================== 工作流封装 ====================

    /**
     * 拍照准备动作：机械臂移动到拍照位置（P2）。
     */
    public boolean moveToPhotoPosition() {
        double[] photoAngles = {61.63, 11.76, -113.88, -34.98, -90.49, -26.47};
        return moveJointDeg(photoAngles, 1.0, 1.0);
    }

    /**
     * 拍照完成后的复位动作（回到 home 位）。
     */
    public boolean moveToHomePosition() {
        double[] homeAngles = {83.55, -21.63, -74.04, 37.12, -90.20, -3.67};
        return moveJointDeg(homeAngles, 1.0, 1.0);
    }

    /**
     * 校准动作：机械臂移动到 P1 点位。
     */
    public boolean moveToCalibratePosition() {
        return moveJointDeg(SCAN_POSITIONS[0].clone(), 1.0, 1.0);
    }

    /**
     * 完整拍照流程：移动到拍照位 → 触发拍照 → 通知 AGV。
     */
    public boolean executePhotoWorkflow(int agvDoIndex) {
        if (!moveToPhotoPosition()) return false;
        if (!setDO(agvDoIndex, true)) return false;
        try {
            Thread.sleep(2000);
        } catch (InterruptedException ignored) {
        }
        if (!setDO(agvDoIndex, false)) return false;
        return moveToHomePosition();
    }

    // ==================== 7 点位扫描（每点位连拍 4 张） ====================

    /** 每个点位连拍张数 */
    private static final int PHOTOS_PER_POSITION = 4;
    /** 连拍间隔（毫秒） */
    private static final int PHOTO_INTERVAL_MS = 200;

    /**
     * 执行 7 点位扫描（P1→P7，每个点位连拍 4 张，共 28 次拍照）。
     *
     * @param settleMs   每个点位稳定等待时间(ms)
     * @param cameraWait 降级模式下的相机等待时间(ms)
     * @return 扫描结果摘要
     */
    public String executeScanPattern(int settleMs, int cameraWait) {
        if (scanning) {
            return "扫描正在运行中，请勿重复启动";
        }
        if (!isConnected()) {
            return "机械臂未连接";
        }

        useVmHandshake = vmCameraTriggerService != null && vmCameraTriggerService.isConnected();
        if (useVmHandshake) {
            log.info("[扫描] 使用 VM 握手模式（真实拍照确认）");
        } else {
            log.warn("[扫描] VM 未连接，降级为固定等待模式（{}ms）", cameraWait);
        }

        scanning = true;
        scanStopped = false;
        int totalPhotos = 0;
        List<String> scanLog = new ArrayList<>();

        try {
            scanLog.add("===== 开始扫描 (P1→P7, 每点位连拍" + PHOTOS_PER_POSITION + "张) =====");
            log.info("[扫描] 开始扫描 (P1→P7, 每点位连拍{}张)", PHOTOS_PER_POSITION);

            for (int i = 0; i < 7; i++) {
                if (scanStopped) break;

                double[] pos = SCAN_POSITIONS[i];
                String posName = "P" + (i + 1);

                scanLog.add(String.format("--- 移动到 %s (J1=%.1f° J2=%.1f° J3=%.1f° J4=%.1f° J5=%.1f° J6=%.1f°) ---",
                        posName, pos[0], pos[1], pos[2], pos[3], pos[4], pos[5]));
                log.info("[扫描] 移动到 {}", posName);

                boolean moved = moveJointDeg(pos, 1.0, 1.0);
                if (!moved) {
                    scanLog.add("[ERROR] 移动失败: " + posName);
                    log.error("[扫描] 移动到 {} 失败", posName);
                    break;
                }

                try {
                    Thread.sleep(settleMs);
                } catch (InterruptedException e) {
                    break;
                }

                for (int shot = 1; shot <= PHOTOS_PER_POSITION; shot++) {
                    if (scanStopped) break;

                    totalPhotos++;
                    scanLog.add(String.format("[%d] %s 第%d/%d张", totalPhotos, posName, shot, PHOTOS_PER_POSITION));
                    log.info("[扫描] 第{}次拍照 -> {} 第{}/{}张", totalPhotos, posName, shot, PHOTOS_PER_POSITION);

                    setDO(0, true);

                    boolean captureOk;
                    if (useVmHandshake) {
                        captureOk = vmCameraTriggerService.triggerCapture();
                        if (!captureOk) {
                            scanLog.add(String.format("[%d] %s 第%d张 拍照超时", totalPhotos, posName, shot));
                            log.warn("[扫描] 第{}次拍照超时 -> {} 第{}张", totalPhotos, posName, shot);
                        }
                    } else {
                        try {
                            Thread.sleep(cameraWait);
                        } catch (InterruptedException e) {
                            break;
                        }
                        captureOk = true;
                    }

                    setDO(0, false);

                    scanLog.add(String.format("[%d] %s 第%d张 %s", totalPhotos, posName, shot, captureOk ? "完成" : "超时"));

                    if (shot < PHOTOS_PER_POSITION) {
                        try {
                            Thread.sleep(PHOTO_INTERVAL_MS);
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                }
            }

            if (!scanStopped) {
                scanLog.add("===== 扫描完成，共 " + totalPhotos + " 次拍照，停留在末位 =====");
                log.info("[扫描] 完成，共{}次拍照，停留在末位", totalPhotos);
            } else {
                scanLog.add("===== 扫描被中止，已完成 " + totalPhotos + " 次拍照 =====");
                log.info("[扫描] 被中止，已完成{}次拍照", totalPhotos);
            }

        } catch (Exception e) {
            scanLog.add("[ERROR] 扫描异常: " + e.getMessage());
            log.error("[扫描] 异常: {}", e.getMessage(), e);
        } finally {
            scanning = false;
            scanStopped = false;
        }

        return String.join("\n", scanLog);
    }

    /** 停止扫描 */
    public void stopScan() {
        scanStopped = true;
        log.info("[扫描] 收到停止信号");
    }

    /** 是否正在扫描 */
    public boolean isScanning() {
        return scanning;
    }
}
