package com.ggbond.defectdetection.hardware.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * VM 相机触发服务 - TCP Server。
 * <p>
 * Java 作为 TCP Server，VisionMaster 作为 TCP Client 连接过来。
 * 协议：Java 发送 "TRIGGER;" → VM 触发拍照；VM 拍完回传 "CAPTURE_DONE"。
 */
@Slf4j
@Service
public class VmCameraTriggerService {

    @Value("${vm.tcp.port:8888}")
    private int tcpPort;

    @Value("${vm.tcp.capture-timeout:5000}")
    private int captureTimeoutMs;

    private ServerSocket serverSocket;
    private volatile Socket vmSocket;
    private volatile OutputStream vmOut;
    private volatile InputStream vmIn;

    private final AtomicBoolean listening = new AtomicBoolean(false);
    private final AtomicBoolean connected = new AtomicBoolean(false);

    /** VM 响应队列：收到 CAPTURE_DONE 时放入 */
    private final BlockingQueue<String> responseQueue = new LinkedBlockingQueue<>();

    private Thread listenerThread;

    @PostConstruct
    public void autoStart() {
        log.info("[VM TCP] Spring Boot 启动，自动开启 TCP Server 监听端口: {}", tcpPort);
        startListening();
    }

    public synchronized void startListening() {
        if (listening.get()) {
            log.warn("VM TCP Server 已在监听中，端口: {}", tcpPort);
            return;
        }

        try {
            serverSocket = new ServerSocket(tcpPort);
            serverSocket.setReuseAddress(true);
            listening.set(true);
            log.info("VM TCP Server 已启动，监听端口: {}", tcpPort);

            listenerThread = new Thread(this::acceptLoop, "vm-tcp-listener");
            listenerThread.setDaemon(true);
            listenerThread.start();

        } catch (IOException e) {
            log.error("VM TCP Server 启动失败，端口: {}", tcpPort, e);
            listening.set(false);
        }
    }

    public synchronized void stopListening() {
        listening.set(false);
        disconnectVm();

        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
        serverSocket = null;

        log.info("VM TCP Server 已停止");
    }

    private void acceptLoop() {
        while (listening.get()) {
            try {
                log.info("等待 VM 连接到端口 {}...", tcpPort);
                Socket client = serverSocket.accept();
                log.info("VM 已连接: {}", client.getRemoteSocketAddress());

                vmSocket = client;
                vmOut = client.getOutputStream();
                vmIn = client.getInputStream();
                connected.set(true);

                Thread readerThread = new Thread(this::readResponseLoop, "vm-tcp-reader");
                readerThread.setDaemon(true);
                readerThread.start();

            } catch (IOException e) {
                if (listening.get()) {
                    log.error("接受 VM 连接失败: {}", e.getMessage());
                }
            }
        }
    }

    private void readResponseLoop() {
        BufferedReader reader = new BufferedReader(new InputStreamReader(vmIn, StandardCharsets.UTF_8));
        try {
            String line;
            while (connected.get() && (line = reader.readLine()) != null) {
                String msg = line.trim();
                log.info("[VM→Java] 收到: {}", msg);

                if ("CAPTURE_DONE".equals(msg)) {
                    responseQueue.offer(msg);
                } else if ("VM_READY".equals(msg)) {
                    log.info("VM 已就绪，等待触发指令");
                }
            }
        } catch (IOException e) {
            if (connected.get()) {
                log.error("读取 VM 响应异常: {}", e.getMessage());
            }
        } finally {
            connected.set(false);
            log.info("VM 连接已断开");
        }
    }

    public boolean triggerCapture() {
        return triggerCapture(captureTimeoutMs);
    }

    /**
     * 触发 VM 拍照并等待完成。
     */
    public boolean triggerCapture(int timeoutMs) {
        if (!connected.get() || vmOut == null) {
            log.warn("VM 未连接，无法触发拍照");
            return false;
        }

        responseQueue.clear();

        try {
            String cmd = "TRIGGER;\r\n";
            vmOut.write(cmd.getBytes(StandardCharsets.UTF_8));
            vmOut.flush();
            log.info("[Java→VM] 已成功向 VM 发送触发拍照指令: {}", cmd.trim());

            try {
                String response = responseQueue.poll(1000, TimeUnit.MILLISECONDS);
                if ("CAPTURE_DONE".equals(response)) {
                    log.info("[Java←VM] 收到 VM 拍照完成确认信号 CAPTURE_DONE");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            return true;

        } catch (IOException e) {
            log.error("[Java→VM] 发送触发指令失败: {}", e.getMessage());
            connected.set(false);
            return false;
        }
    }

    private void disconnectVm() {
        connected.set(false);
        try {
            if (vmOut != null) vmOut.close();
        } catch (Exception ignored) {
        }
        try {
            if (vmIn != null) vmIn.close();
        } catch (Exception ignored) {
        }
        try {
            if (vmSocket != null) vmSocket.close();
        } catch (Exception ignored) {
        }
        vmOut = null;
        vmIn = null;
        vmSocket = null;
    }

    public boolean isConnected() {
        return connected.get();
    }

    public boolean isListening() {
        return listening.get();
    }

    public int getTcpPort() {
        return tcpPort;
    }

    @PreDestroy
    public void shutdown() {
        stopListening();
    }
}
