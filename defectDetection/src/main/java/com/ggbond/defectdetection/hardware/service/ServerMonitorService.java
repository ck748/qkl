package com.ggbond.defectdetection.hardware.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ggbond.defectdetection.hardware.pojo.SystemMonitorVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * 采集本机"边缘算力服务器"的真实运行数据。
 *
 * <p>数据源为本机 SysMon 采集服务（默认 http://127.0.0.1:9010/api/v1/snapshot，1 秒采样），
 * 将其快照映射为设备管理页使用的 {@link SystemMonitorVO}。</p>
 */
@Slf4j
@Service
public class ServerMonitorService {

    private static final double GB = 1024d * 1024d * 1024d;
    private static final double MB = 1024d * 1024d;

    @Value("${server.monitor.url:http://127.0.0.1:9010/api/v1/snapshot}")
    private String monitorApiUrl;

    private final RestTemplate restTemplate;

    public ServerMonitorService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(3000);
        this.restTemplate = new RestTemplate(factory);
    }

    public SystemMonitorVO getSystemMonitorData() {
        try {
            JsonNode root = restTemplate.getForObject(monitorApiUrl, JsonNode.class);
            if (root == null || root.isMissingNode()) {
                return null;
            }
            return mapSnapshot(root);
        } catch (Exception e) {
            log.error("获取服务器监控数据失败(url={}): {}", monitorApiUrl, e.getMessage());
            return null;
        }
    }

    private SystemMonitorVO mapSnapshot(JsonNode root) {
        JsonNode host = root.path("host");
        JsonNode cpu = root.path("cpu");
        JsonNode mem = root.path("memory");
        JsonNode net = root.path("network");

        SystemMonitorVO vo = new SystemMonitorVO();
        vo.setSuccess(true);
        vo.setTimestamp(root.path("ts").asLong(System.currentTimeMillis()));

        // ---- 系统信息 ----
        SystemMonitorVO.SystemInfo sys = new SystemMonitorVO.SystemInfo();
        sys.setHostname(text(host, "hostname"));
        sys.setSystem(text(root, "platform"));
        sys.setRelease(text(host, "os"));
        sys.setVersion(text(host, "kernel"));
        sys.setMachine(text(host, "arch"));
        sys.setUptime(host.path("uptimeSeconds").asLong(0));
        if (host.hasNonNull("bootTime")) {
            sys.setBootTime(host.path("bootTime").asLong());
        }
        vo.setSystem(sys);

        // ---- CPU：物理核 / 逻辑线程 / 总占用率 / 型号 ----
        SystemMonitorVO.Cpu cpuVo = new SystemMonitorVO.Cpu();
        cpuVo.setUsage(round1(cpu.path("usagePercent").asDouble(0)));
        cpuVo.setCores(host.path("physicalCores").asInt(cpu.path("logicalCores").asInt(0)));
        cpuVo.setThreads(host.path("logicalCores").asInt(0));
        cpuVo.setCpuModel(text(host, "cpuModel"));
        vo.setCpu(cpuVo);

        // ---- 内存：字节 -> GB ----
        SystemMonitorVO.Memory memVo = new SystemMonitorVO.Memory();
        memVo.setTotal(round1(mem.path("totalBytes").asDouble(0) / GB));
        memVo.setUsed(round1(mem.path("usedBytes").asDouble(0) / GB));
        memVo.setAvailable(round1(mem.path("availableBytes").asDouble(0) / GB));
        memVo.setUsage(round1(mem.path("usagePercent").asDouble(0)));
        vo.setMemory(memVo);

        // ---- 磁盘：取根分区 "/"（无则第一块）----
        JsonNode disk = pickRootDisk(root.path("disks"));
        if (disk != null) {
            SystemMonitorVO.Disk diskVo = new SystemMonitorVO.Disk();
            diskVo.setTotal(round1(disk.path("totalBytes").asDouble(0) / GB));
            diskVo.setUsed(round1(disk.path("usedBytes").asDouble(0) / GB));
            diskVo.setFree(round1(disk.path("availableBytes").asDouble(0) / GB));
            diskVo.setUsage(round1(disk.path("usagePercent").asDouble(0)));
            vo.setDisk(diskVo);
        }

        // ---- 网络：实时上/下行 字节每秒 -> MB/s ----
        SystemMonitorVO.Network netVo = new SystemMonitorVO.Network();
        netVo.setBytesSent(round2(net.path("txBytesPerSec").asDouble(0) / MB));
        netVo.setBytesRecv(round2(net.path("rxBytesPerSec").asDouble(0) / MB));
        vo.setNetwork(netVo);

        // ---- 系统负载：1/5/15 分钟平均负载 + 进程/线程数（替代无硬件支撑的 GPU 指标）----
        JsonNode load = root.path("load");
        SystemMonitorVO.Load loadVo = new SystemMonitorVO.Load();
        loadVo.setLoad1(round2(load.path("load1").asDouble(0)));
        loadVo.setLoad5(round2(load.path("load5").asDouble(0)));
        loadVo.setLoad15(round2(load.path("load15").asDouble(0)));
        loadVo.setRunningProcesses(load.path("runningProcesses").asInt(0));
        loadVo.setTotalProcesses(load.path("totalProcesses").asInt(0));
        loadVo.setTotalThreads(load.path("totalThreads").asInt(0));
        vo.setLoad(loadVo);

        return vo;
    }

    private JsonNode pickRootDisk(JsonNode disks) {
        if (disks == null || !disks.isArray() || disks.isEmpty()) {
            return null;
        }
        for (JsonNode d : disks) {
            if ("/".equals(d.path("mount").asText())) {
                return d;
            }
        }
        return disks.get(0);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }

    private static double round1(double v) {
        return Math.round(v * 10d) / 10d;
    }

    private static double round2(double v) {
        return Math.round(v * 100d) / 100d;
    }
}
