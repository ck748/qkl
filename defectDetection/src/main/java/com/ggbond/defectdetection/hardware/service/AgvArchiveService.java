package com.ggbond.defectdetection.hardware.service;

import com.ggbond.defectdetection.hardware.agvdb.AgvEventGate;
import com.ggbond.defectdetection.hardware.agvdb.AgvLiveRules;
import com.ggbond.defectdetection.hardware.agvdb.AgvState;
import com.ggbond.defectdetection.hardware.agvdb.FaultCodes;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;

/**
 * 把 qkl 后端收到的 AGV 0x25 状态帧追加到 sysmon.agv_samples。
 *
 * <p>表结构、字段含义、事件触发条件与 xbot-agv-java v1.5.0 保持一致：
 * 首帧写一条；之后只在运动状态、错误码、避障标志或电量进入更低等级时写。
 * 写库在独立线程执行，不阻塞串口读取线程。</p>
 */
@Slf4j
@Service
public class AgvArchiveService {

    /** xbot-agv-java v1.5.0 的物理列顺序（不含自增 id 和默认 created_at）。 */
    private static final String COLUMNS =
            "ts, unix_ms, agv_id, sample_type, battery_pct, speed_mps, "
                    + "task_status, anomaly_type, alarm_level, alarm_name, rule_id, description, basis, "
                    + "record_source, car_id, configured_speed_mps, stop_flag, obstacle_stop, arrival_stop, "
                    + "command_stop, paused, current_station, target_station, max_stations, work_mode, "
                    + "error_code, error_text, external_sensor, distance_raw, distance_cm_est, head_tail_marker, "
                    + "laser_sensor_raw, laser_obstacle, lift_status, attachment_status, raw_frame, raw_json, "
                    + "load_kg, position_x_mm, position_y_mm, nav_deviation_mm, obstacle_distance_cm, "
                    + "comm_latency_ms, comm_lost_ms, estop, collision";
    private static final int PARAM_COUNT = 46;
    private static final String RECORD_SOURCE = "xbot-rs485";
    private static final DateTimeFormatter ISO_OFFSET_MS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.ROOT)
                    .withZone(ZoneId.systemDefault());

    private final AgvEventGate eventGate = new AgvEventGate();
    private final ScheduledExecutorService writer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "agv-db-writer");
        t.setDaemon(true);
        return t;
    });

    @Value("${agv.archive.enabled:false}")
    private boolean enabled;
    @Value("${agv.archive.url:}")
    private String url;
    @Value("${agv.archive.username:}")
    private String username;
    @Value("${agv.archive.password:}")
    private String password;
    @Value("${agv.archive.table:agv_samples}")
    private String table;

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ignored) {
            // 项目已有 mysql-connector-j；万一换驱动，下面 DriverManager 会给出明确错误。
        }
    }

    @PostConstruct
    void startupLog() {
        if (!enabled) {
            log.info("[AGV-DB] archive disabled");
            return;
        }
        if (url == null || url.isBlank()) {
            log.warn("[AGV-DB] archive enabled but agv.archive.url is blank");
            return;
        }
        log.info("[AGV-DB] archive enabled: url={}, table={}, user={}", url, table, username);
    }

    @PreDestroy
    void shutdown() {
        writer.shutdownNow();
    }

    /**
     * AgvSerialService.handleStatusFrame() 每收到一帧合法 0x25 状态帧调用一次。
     * f 为包含 A5 5A 的原始帧数组，o 为帧首 A5 的下标。
     */
    public void archiveFromFrame(byte[] f, int o) {
        if (!enabled || url == null || url.isBlank()) {
            return;
        }
        if (f == null || o < 0 || o + 30 > f.length) {
            return;
        }
        int frameLen = f[o + 2] & 0xFF;
        if (frameLen < 30 || o + frameLen > f.length || (f[o + 3] & 0xFF) != 0x25) {
            return;
        }

        try {
            long receivedAtMs = System.currentTimeMillis();
            int carId = u(f, o + 4);
            int battery = u(f, o + 5);
            int configuredSpeedMh = u(f, o + 6) | (u(f, o + 7) << 8);
            boolean stopFlag = u(f, o + 8) != 0;
            boolean obstacleStop = u(f, o + 9) != 0;
            boolean arrivalStop = u(f, o + 10) != 0;
            boolean commandStop = u(f, o + 11) != 0;

            // 实车后退时实时速度是 int16 二补码（例如 0xFC94 = -876 m/h），不能当无符号读。
            int rawActualSpeed = u(f, o + 12) | (u(f, o + 13) << 8);
            int actualSpeedMh = rawActualSpeed >= 0x8000 ? rawActualSpeed - 0x10000 : rawActualSpeed;

            int currentStation = u(f, o + 14);
            int targetStation = u(f, o + 15);
            int errorCode = u(f, o + 16);
            int maxStations = u(f, o + 17);
            int workMode = u(f, o + 18);
            int externalSensor = u(f, o + 19);
            long distanceRaw = (long) u(f, o + 20)
                    | ((long) u(f, o + 21) << 8)
                    | ((long) u(f, o + 22) << 16)
                    | ((long) u(f, o + 23) << 24);
            double distanceCm = Math.round(distanceRaw * 48.0 / 90.0 * 10.0) / 10.0;
            boolean paused = u(f, o + 24) != 0;
            int headTailMarker = u(f, o + 25);
            int laserSensorRaw = u(f, o + 26);
            boolean laserObstacle = laserSensorRaw == 1;
            int liftStatus = u(f, o + 27);
            int attachmentStatus = u(f, o + 28);

            AgvState state = new AgvState(
                    receivedAtMs, carId, battery, configuredSpeedMh,
                    stopFlag, obstacleStop, arrivalStop, commandStop, actualSpeedMh,
                    currentStation, targetStation, errorCode, maxStations, workMode,
                    externalSensor, distanceRaw, distanceCm, paused, headTailMarker,
                    laserSensorRaw, laserObstacle, liftStatus, attachmentStatus);

            // 事件生效条件与 xbot v1.5.0 相同；首帧必写。
            if (!eventGate.shouldWrite(state)) {
                return;
            }

            AgvLiveRules.Classification c = AgvLiveRules.classify(state);
            String rawFrame = hex(f, o, frameLen);

            Object[] p = new Object[PARAM_COUNT];
            int i = 0;
            p[i++] = ISO_OFFSET_MS.format(Instant.ofEpochMilli(receivedAtMs));
            p[i++] = receivedAtMs;
            p[i++] = String.format(Locale.ROOT, "AGV-%02d", carId);
            p[i++] = c.sampleType();
            p[i++] = battery >= 0 && battery <= 100 ? battery : null;
            p[i++] = state.actualSpeedMps();
            p[i++] = AgvLiveRules.taskStatus(state);
            p[i++] = c.anomalyType();
            p[i++] = c.alarmLevel();
            p[i++] = c.alarmName();
            p[i++] = c.ruleId();
            p[i++] = c.description();
            p[i++] = c.basis();
            p[i++] = RECORD_SOURCE;
            p[i++] = carId;
            p[i++] = configuredSpeedMh / 3600.0;
            p[i++] = stopFlag ? 1 : 0;
            p[i++] = obstacleStop ? 1 : 0;
            p[i++] = arrivalStop ? 1 : 0;
            p[i++] = commandStop ? 1 : 0;
            p[i++] = paused ? 1 : 0;
            p[i++] = currentStation;
            p[i++] = targetStation;
            p[i++] = maxStations;
            p[i++] = workMode;
            p[i++] = errorCode;
            p[i++] = FaultCodes.describe(errorCode);
            p[i++] = externalSensor;
            p[i++] = distanceRaw;
            p[i++] = distanceCm;
            p[i++] = headTailMarker;
            p[i++] = laserSensorRaw;
            p[i++] = laserObstacle ? 1 : 0;
            p[i++] = liftStatus;
            p[i++] = attachmentStatus;
            p[i++] = rawFrame;
            p[i++] = state.toJsonString();

            // 0x25 没有的 9 个标准列：按 xbot v1.5.0 的正常基线填充（非实测）。
            p[i++] = 0.0;   // load_kg
            p[i++] = 0.0;   // position_x_mm
            p[i++] = 0.0;   // position_y_mm
            p[i++] = 0.0;   // nav_deviation_mm
            p[i++] = 300.0; // obstacle_distance_cm
            p[i++] = 50.0;  // comm_latency_ms
            p[i++] = 0.0;   // comm_lost_ms
            p[i++] = 0;     // estop
            p[i++] = 0;     // collision

            final int count = i;
            if (count != PARAM_COUNT) {
                throw new IllegalStateException("parameter count mismatch: " + count + " != " + PARAM_COUNT);
            }
            try {
                writer.execute(() -> writeRow(p));
            } catch (RejectedExecutionException ignored) {
                // 正在关闭
            }
        } catch (Exception ex) {
            log.warn("[AGV-DB] archive parse/dispatch failed: {}", ex.getMessage());
        }
    }

    private void writeRow(Object[] p) {
        String sql = "INSERT INTO `" + safeTable() + "` (" + COLUMNS + ") VALUES ("
                + "?,".repeat(PARAM_COUNT - 1) + "?)";
        try (Connection connection = DriverManager.getConnection(url, username, password);
            PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < PARAM_COUNT; i++) {
                if (p[i] == null) {
                    if (i == 4) {
                        ps.setNull(i + 1, Types.DOUBLE);       // battery_pct 非法时
                    } else if (i == 8) {
                        ps.setNull(i + 1, Types.INTEGER);      // 未映射异常：alarm_level 留空
                    } else {
                        ps.setObject(i + 1, null);
                    }
                } else {
                    ps.setObject(i + 1, p[i]);
                }
            }
            int updated = ps.executeUpdate();
            if (updated != 1) {
                log.warn("[AGV-DB] unexpected update count: {}", updated);
                return;
            }
            log.info("[AGV-DB] row written: ts={} car={} battery={} table={}",
                    p[1], p[14], p[4], safeTable());
        } catch (Exception ex) {
            log.warn("[AGV-DB] write failed: {}", ex.getMessage());
        }
    }

    private String safeTable() {
        String t = table == null ? "agv_samples" : table.trim();
        if (!t.matches("[A-Za-z0-9_]{1,64}")) {
            throw new IllegalArgumentException("invalid agv.archive.table: " + t);
        }
        if (t.equalsIgnoreCase("sysmon_metrics")) {
            throw new IllegalArgumentException("agv.archive.table must not be sysmon_metrics");
        }
        return t;
    }

    private static int u(byte[] f, int i) {
        return f[i] & 0xFF;
    }

    private static String hex(byte[] f, int o, int len) {
        StringBuilder sb = new StringBuilder(len * 3);
        for (int i = 0; i < len; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(String.format(Locale.ROOT, "%02X", f[o + i] & 0xFF));
        }
        return sb.toString();
    }
}
