package com.ggbond.defectdetection.hardware.pojo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 边缘算力服务器监控数据，对应设备管理页的实时指标卡片。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SystemMonitorVO {

    private Cpu cpu;
    private Disk disk;
    private Memory memory;
    private Network network;
    private Load load;
    private Boolean success;
    private SystemInfo system;
    private Long timestamp;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Cpu {
        private Integer cores;
        private Integer threads;
        private Double usage;
        private String cpuModel;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Disk {
        private Double free;
        private Double total;
        private Double usage;
        private Double used;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Memory {
        private Double available;
        private Double total;
        private Double usage;
        private Double used;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Network {
        private Double bytesRecv;
        private Double bytesSent;
        private Long packetsRecv;
        private Long packetsSent;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Load {
        private Double load1;
        private Double load5;
        private Double load15;
        private Integer runningProcesses;
        private Integer totalProcesses;
        private Integer totalThreads;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SystemInfo {
        private String hostname;
        private String machine;
        private String pythonVersion;
        private String release;
        private String system;
        private Long uptime;
        private String version;
        private Long bootTime;
    }
}
