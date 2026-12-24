package com.ggbond.defectdetection.hardware.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * 把发往 AUBO 机械臂的运动指令（moveJoint / moveLine）追加到 sysmon.aubo_samples。
 *
 * <p>控制器未开放实时反馈接口，因此记录的是"最后发送的目标值"，与
 * AuboRealtimeService 展示口径一致。写库在独立线程执行，不阻塞指令发送线程。</p>
 */
@Slf4j
@Service
public class AuboArchiveService {

    private static final String COLUMNS =
            "ts, unix_ms, robot_id, event_type, "
                    + "joint1_rad, joint2_rad, joint3_rad, joint4_rad, joint5_rad, joint6_rad, "
                    + "joint1_deg, joint2_deg, joint3_deg, joint4_deg, joint5_deg, joint6_deg, "
                    + "pose_x_mm, pose_y_mm, pose_z_mm, pose_rx_rad, pose_ry_rad, pose_rz_rad, "
                    + "velocity, acceleration, success, description, record_source, raw_script";
    private static final int PARAM_COUNT = 28;
    private static final String RECORD_SOURCE = "aubo-tcp-30002";
    private static final DateTimeFormatter ISO_OFFSET_MS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.ROOT)
                    .withZone(ZoneId.systemDefault());

    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "aubo-db-writer");
        t.setDaemon(true);
        return t;
    });

    @Value("${aubo.archive.enabled:false}")
    private boolean enabled;
    @Value("${aubo.archive.url:}")
    private String url;
    @Value("${aubo.archive.username:}")
    private String username;
    @Value("${aubo.archive.password:}")
    private String password;
    @Value("${aubo.archive.table:aubo_samples}")
    private String table;
    @Value("${aubo.archive.robot-id:AUBO-01}")
    private String robotId;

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
            log.info("[AUBO-DB] archive disabled");
            return;
        }
        if (url == null || url.isBlank()) {
            log.warn("[AUBO-DB] archive enabled but aubo.archive.url is blank");
            return;
        }
        log.info("[AUBO-DB] archive enabled: url={}, table={}, user={}", url, table, username);
    }

    @PreDestroy
    void shutdown() {
        writer.shutdownNow();
    }

    /** moveJoint 发送后调用，jointRad 为 6 轴目标角（弧度）。 */
    public void archiveJointMove(double[] jointRad, double velocity, double acceleration,
                                 boolean success, String rawScript, String description) {
        if (!usable()) {
            return;
        }
        Object[] p = baseParams("move_joint", success, description, rawScript);
        int i = 4;
        for (int j = 0; j < 6 && j < jointRad.length; j++) {
            p[i++] = jointRad[j];
        }
        for (; i < 10; i++) {
            p[i++] = null;
        }
        for (int j = 0; j < 6 && j < jointRad.length; j++) {
            p[i++] = Math.toDegrees(jointRad[j]);
        }
        for (; i < 16; i++) {
            p[i++] = null;
        }
        fillPoseAndTail(p, i, null, velocity, acceleration);
        dispatch(p);
    }

    /** moveLine 发送后调用，pose 为 6 元素位姿（米 / 弧度），入库换算回 mm。 */
    public void archiveLineMove(double[] poseMeters, double velocity, double acceleration,
                                boolean success, String rawScript, String description) {
        if (!usable()) {
            return;
        }
        Object[] p = baseParams("move_line", success, description, rawScript);
        int i = 4;
        for (; i < 16; i++) {
            p[i++] = null; // 直线指令没有关节角
        }
        fillPoseAndTail(p, i, poseMeters, velocity, acceleration);
        dispatch(p);
    }

    private boolean usable() {
        return enabled && url != null && !url.isBlank();
    }

    private Object[] baseParams(String eventType, boolean success, String description, String rawScript) {
        long now = System.currentTimeMillis();
        Object[] p = new Object[PARAM_COUNT];
        p[0] = ISO_OFFSET_MS.format(Instant.ofEpochMilli(now));
        p[1] = now;
        p[2] = robotId;
        p[3] = eventType;
        p[24] = success ? 1 : 0;
        p[25] = description;
        p[26] = RECORD_SOURCE;
        p[27] = rawScript;
        return p;
    }

    /** p[16..21] 位姿（mm/rad），p[22..23] 速度/加速度。pose 可为 null。 */
    private static void fillPoseAndTail(Object[] p, int from, double[] poseMeters,
                                        double velocity, double acceleration) {
        int i = Math.max(from, 16);
        for (int j = 0; j < 6 && poseMeters != null && j < poseMeters.length; j++) {
            p[i++] = j < 3 ? poseMeters[j] * 1000.0 : poseMeters[j];
        }
        for (; i < 22; i++) {
            p[i] = null;
        }
        p[22] = velocity;
        p[23] = acceleration;
    }

    private void dispatch(Object[] p) {
        try {
            writer.execute(() -> writeRow(p));
        } catch (RejectedExecutionException ignored) {
            // 正在关闭
        }
    }

    private void writeRow(Object[] p) {
        String sql = "INSERT INTO `" + safeTable() + "` (" + COLUMNS + ") VALUES ("
                + "?,".repeat(PARAM_COUNT - 1) + "?)";
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < PARAM_COUNT; i++) {
                ps.setObject(i + 1, p[i]);
            }
            int updated = ps.executeUpdate();
            if (updated != 1) {
                log.warn("[AUBO-DB] unexpected update count: {}", updated);
                return;
            }
            log.info("[AUBO-DB] row written: ts={} event={} table={}", p[1], p[3], safeTable());
        } catch (Exception ex) {
            log.warn("[AUBO-DB] write failed: {}", ex.getMessage());
        }
    }

    private String safeTable() {
        String t = table == null ? "aubo_samples" : table.trim();
        if (!t.matches("[A-Za-z0-9_]{1,64}")) {
            throw new IllegalArgumentException("invalid aubo.archive.table: " + t);
        }
        return t;
    }
}
