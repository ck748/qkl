package com.ggbond.defectdetection.hardware.controller;

import lombok.extern.slf4j.Slf4j;
import com.ggbond.defectdetection.common.Result;
import com.ggbond.defectdetection.hardware.service.AuboRealtimeService;
import com.ggbond.defectdetection.hardware.service.AuboRobotService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AUBO 机械臂控制接口（方案A：TCP 发送 Lua 脚本）。
 */
@RestController
@Slf4j
@RequestMapping("/aubo")
public class AuboController {

    @Autowired
    private AuboRobotService auboRobotService;

    @Autowired(required = false)
    private AuboRealtimeService auboRealtimeService;

    /** 扫描任务线程池 */
    private final ExecutorService scanExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "aubo-scan-thread");
        t.setDaemon(true);
        return t;
    });

    /** 最近一次扫描日志 */
    private volatile String lastScanLog = "";

    /** 连接机械臂控制器 */
    @PostMapping("/connect")
    public Result connect(@RequestBody(required = false) Map<String, Object> body) {
        try {
            String host = body != null && body.containsKey("host") ? (String) body.get("host") : null;
            Integer port = body != null && body.containsKey("port")
                    ? Integer.parseInt(String.valueOf(body.get("port"))) : null;

            boolean ok;
            if (host != null && port != null) {
                ok = auboRobotService.connect(host, port);
            } else {
                ok = auboRobotService.connect();
            }
            return ok ? Result.success("机械臂已连接") : Result.fail("机械臂连接失败");
        } catch (Exception e) {
            log.error("机械臂连接失败: {}", e.getMessage(), e);
            return Result.fail("连接失败: " + e.getMessage());
        }
    }

    /** 断开机械臂 */
    @PostMapping("/disconnect")
    public Result disconnect() {
        auboRobotService.disconnect();
        return Result.success("机械臂已断开");
    }

    /** 连接状态 */
    @GetMapping("/status")
    public Result status() {
        return Result.success("查询成功", mapOf("connected", auboRobotService.isConnected()));
    }

    /** 发送自定义 Lua 脚本 */
    @PostMapping("/script")
    public Result sendScript(@RequestBody Map<String, String> body) {
        String script = body.get("script");
        if (script == null || script.isEmpty()) {
            return Result.fail("脚本内容为空");
        }
        boolean ok = auboRobotService.sendScript(script);
        return ok ? Result.success("脚本已发送") : Result.fail("脚本发送失败");
    }

    /** 设置 DO 输出 */
    @PostMapping("/setDO")
    public Result setDO(@RequestBody Map<String, Object> body) {
        int index = Integer.parseInt(String.valueOf(body.get("index")));
        boolean value = Boolean.parseBoolean(String.valueOf(body.get("value")));
        boolean ok = auboRobotService.setDO(index, value);
        return ok ? Result.success(String.format("DO%d = %s", index, value)) : Result.fail("设置失败");
    }

    /** 设置速度比例 */
    @PostMapping("/setSpeed")
    public Result setSpeed(@RequestBody Map<String, Object> body) {
        double fraction = Double.parseDouble(String.valueOf(body.get("fraction")));
        boolean ok = auboRobotService.setSpeedFraction(fraction);
        return ok ? Result.success("速度已设置") : Result.fail("设置失败");
    }

    /** 关节运动 */
    @PostMapping("/moveJoint")
    public Result moveJoint(@RequestBody Map<String, Object> body) {
        try {
            double[] angles = new double[6];
            for (int i = 0; i < 6; i++) {
                angles[i] = Double.parseDouble(String.valueOf(body.get("j" + (i + 1))));
            }
            double velocity = body.containsKey("velocity")
                    ? Double.parseDouble(String.valueOf(body.get("velocity"))) : 1.0;
            double acceleration = body.containsKey("acceleration")
                    ? Double.parseDouble(String.valueOf(body.get("acceleration"))) : 1.0;
            boolean ok = auboRobotService.moveJoint(angles, velocity, acceleration);
            return ok ? Result.success("关节运动指令已发送") : Result.fail("运动指令发送失败");
        } catch (Exception e) {
            return Result.fail("参数错误: " + e.getMessage());
        }
    }

    /** 直线运动 */
    @PostMapping("/moveLine")
    public Result moveLine(@RequestBody Map<String, Object> body) {
        try {
            double[] pose = new double[6];
            String[] keys = {"x", "y", "z", "rx", "ry", "rz"};
            for (int i = 0; i < 6; i++) {
                pose[i] = Double.parseDouble(String.valueOf(body.get(keys[i])));
            }
            double velocity = body.containsKey("velocity")
                    ? Double.parseDouble(String.valueOf(body.get("velocity"))) : 1.0;
            double acceleration = body.containsKey("acceleration")
                    ? Double.parseDouble(String.valueOf(body.get("acceleration"))) : 1.0;
            boolean ok = auboRobotService.moveLine(pose, velocity, acceleration);
            return ok ? Result.success("直线运动指令已发送") : Result.fail("运动指令发送失败");
        } catch (Exception e) {
            return Result.fail("参数错误: " + e.getMessage());
        }
    }

    /** 停止运动 */
    @PostMapping("/stop")
    public Result stop() {
        boolean ok = auboRobotService.stopMotion();
        return ok ? Result.success("已发送停止指令") : Result.fail("停止指令发送失败");
    }

    /** 移动到拍照位置 */
    @PostMapping("/photo/moveToPosition")
    public Result moveToPhotoPosition(@RequestBody(required = false) Map<String, Object> body) {
        if (body != null) {
            log.info("收到参数: j1={}, j2={}, j3={}, j4={}, j5={}, j6={}",
                    body.get("j1"), body.get("j2"), body.get("j3"),
                    body.get("j4"), body.get("j5"), body.get("j6"));
        }
        log.info("触发机械臂移动至拍照位置点位（固定角度）");
        boolean ok = auboRobotService.moveToPhotoPosition();
        return ok ? Result.success("已移动到拍照位置") : Result.fail("移动失败");
    }

    /** 回到原位 */
    @PostMapping("/photo/moveToHome")
    public Result moveToHomePosition() {
        boolean ok = auboRobotService.moveToHomePosition();
        return ok ? Result.success("已回到原位") : Result.fail("移动失败");
    }

    /** 校准：移动到 P1 点位 */
    @PostMapping("/photo/moveToCalibrate")
    public Result moveToCalibratePosition() {
        boolean ok = auboRobotService.moveToCalibratePosition();
        return ok ? Result.success("已移动到校准位(P1)") : Result.fail("移动失败");
    }

    /** 执行完整拍照流程（移动→拍照→通知AGV→复位） */
    @PostMapping("/photo/execute")
    public Result executePhotoWorkflow(@RequestBody(required = false) Map<String, Object> body) {
        int agvDoIndex = body != null && body.containsKey("agvDoIndex")
                ? Integer.parseInt(String.valueOf(body.get("agvDoIndex"))) : 0;
        boolean ok = auboRobotService.executePhotoWorkflow(agvDoIndex);
        return ok ? Result.success("拍照流程执行完成") : Result.fail("拍照流程执行失败");
    }

    // ==================== 7 点位扫描 ====================

    /**
     * 启动 7 点位扫描（异步执行，28 次拍照）。
     */
    @PostMapping("/scan/start")
    public Result startScan(@RequestBody(required = false) Map<String, Object> body) {
        if (auboRobotService.isScanning()) {
            return Result.fail("扫描正在运行中，请勿重复启动");
        }
        if (!auboRobotService.isConnected()) {
            return Result.fail("机械臂未连接");
        }

        int settleMs = body != null && body.containsKey("settleMs")
                ? Integer.parseInt(String.valueOf(body.get("settleMs"))) : 1500;
        int cameraWait = body != null && body.containsKey("cameraWait")
                ? Integer.parseInt(String.valueOf(body.get("cameraWait"))) : 2000;

        scanExecutor.submit(() -> {
            log.info("[扫描] 开始执行，settleMs={}, cameraWait={}", settleMs, cameraWait);
            lastScanLog = auboRobotService.executeScanPattern(settleMs, cameraWait);
            log.info("[扫描] 执行完毕");
        });

        return Result.success("扫描已启动（共 28 次拍照，预计约 "
                + (28 * (settleMs + cameraWait) / 1000) + " 秒）");
    }

    /** 停止扫描 */
    @PostMapping("/scan/stop")
    public Result stopScan() {
        auboRobotService.stopScan();
        return Result.success("已发送停止信号");
    }

    /** 扫描状态 */
    @GetMapping("/scan/status")
    public Result scanStatus() {
        return Result.success("查询成功", mapOf(
                "scanning", auboRobotService.isScanning(),
                "lastLog", lastScanLog != null ? lastScanLog : ""
        ));
    }

    /** 实时关节角度（弧度 + 角度） */
    @GetMapping("/realtime")
    public Result realtime() {
        if (auboRealtimeService == null || !auboRealtimeService.getConnected().get()) {
            return Result.success("实时数据未连接", mapOf(
                    "connected", false,
                    "joints_rad", new double[]{0, 0, 0, 0, 0, 0},
                    "joints_deg", new double[]{0, 0, 0, 0, 0, 0}
            ));
        }
        double[] rad = auboRealtimeService.getJointAngles();
        double[] deg = auboRealtimeService.getJointAnglesDeg();
        return Result.success("查询成功", mapOf(
                "connected", true,
                "joints_rad", rad,
                "joints_deg", deg,
                "lastUpdate", auboRealtimeService.getLastUpdateTime()
        ));
    }

    /** 启动实时数据监听 */
    @PostMapping("/realtime/start")
    public Result startRealtime() {
        if (auboRealtimeService == null) {
            return Result.fail("实时数据服务未启用");
        }
        auboRealtimeService.start();
        return Result.success("实时数据监听已启动");
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }
}
