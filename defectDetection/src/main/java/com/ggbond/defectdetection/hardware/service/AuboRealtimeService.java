package com.ggbond.defectdetection.hardware.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AUBO 机械臂实时关节角度服务：通过 RTDE 端口（30010）订阅 R1_actual_q，回读真实关节位置。
 * <p>
 * RTDE 是只读数据流，不占用 30002 脚本通道、不打断正在执行的运动程序。
 * 订阅报文（AUBO 官方 RTDE 协议，JSON 帧）：
 * [100,{"chanel":0,"frequency":10.0,"segments":["R1_actual_q"],"to_server":false,"trigger":0}]
 * 推送帧格式：[通道号, [6 轴实际角度 rad], ...]，多帧无分隔符连续拼接，按方括号配平分帧。
 */
@Slf4j
@Service
public class AuboRealtimeService {

    @Value("${aubo.host:192.168.1.6}")
    private String host;

    @Value("${aubo.rtde-port:30010}")
    private int rtdePort;

    @Value("${aubo.rtde-frequency:10.0}")
    private double frequency;

    /** RTDE 数据流是否活跃 */
    @Getter
    private final AtomicBoolean connected = new AtomicBoolean(false);

    /** 最后收到有效数据的时间戳 */
    @Getter
    private volatile long lastUpdateTime = 0;

    private volatile double[] jointRad = new double[6];
    private volatile boolean running = false;
    private Thread worker;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public double[] getJointAngles() {
        return jointRad.clone();
    }

    public double[] getJointAnglesDeg() {
        double[] deg = new double[6];
        double[] rad = jointRad;
        for (int i = 0; i < 6; i++) deg[i] = Math.toDegrees(rad[i]);
        return deg;
    }

    @PostConstruct
    public void start() {
        if (running) return;
        running = true;
        worker = new Thread(this::runLoop, "aubo-rtde");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        running = false;
        connected.set(false);
        log.info("[AUBO-RT] 实时数据服务已停止");
    }

    private void runLoop() {
        while (running) {
            try (Socket socket = new Socket(host, rtdePort)) {
                socket.setSoTimeout(5000);
                String subscribe = "[100,{\"chanel\":0,\"frequency\":" + frequency
                        + ",\"segments\":[\"R1_actual_q\"],\"to_server\":false,\"trigger\":0}]\n";
                socket.getOutputStream().write(subscribe.getBytes(StandardCharsets.UTF_8));
                socket.getOutputStream().flush();
                log.info("[AUBO-RTDE] 已连接 {}:{} 并订阅 R1_actual_q（{}Hz）", host, rtdePort, frequency);

                InputStream in = socket.getInputStream();
                byte[] chunk = new byte[8192];
                StringBuilder frame = new StringBuilder();
                int depth = 0;
                while (running) {
                    int len = in.read(chunk);
                    if (len < 0) break;
                    for (int i = 0; i < len; i++) {
                        char c = (char) (chunk[i] & 0xFF);
                        if (c == '[') {
                            if (depth == 0) frame.setLength(0);
                            depth++;
                            frame.append(c);
                        } else if (c == ']') {
                            depth--;
                            frame.append(c);
                            if (depth == 0) handleFrame(frame.toString());
                        } else if (depth > 0) {
                            frame.append(c);
                        }
                    }
                }
            } catch (Exception e) {
                if (running) log.debug("[AUBO-RTDE] 连接中断: {}", e.getMessage());
            }
            connected.set(false);
            if (running) {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ignored) {
                }
            }
        }
        connected.set(false);
    }

    private void handleFrame(String json) {
        try {
            JsonNode arr = MAPPER.readTree(json);
            if (!arr.isArray() || arr.size() < 2) return;
            JsonNode q = arr.get(1);
            if (!q.isArray() || q.size() < 6) return;
            double[] rad = new double[6];
            for (int i = 0; i < 6; i++) rad[i] = q.get(i).asDouble();
            jointRad = rad;
            lastUpdateTime = System.currentTimeMillis();
            connected.set(true);
        } catch (Exception ignored) {
            // 连接初期的 reverse.json schema 帧等非数据帧会落到这里，忽略即可
        }
    }
}
