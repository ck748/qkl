package com.ggbond.defectdetection.hardware.service;

import lombok.extern.slf4j.Slf4j;
import com.ggbond.defectdetection.hardware.pojo.SystemMonitorVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * 代理边缘算力服务器的监控接口（外部 Python 服务）。
 */
@Slf4j
@Service
public class ServerMonitorService {

    @Value("${server.monitor.url:http://192.168.1.3:5000/api/system}")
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
            return restTemplate.getForObject(monitorApiUrl, SystemMonitorVO.class);
        } catch (Exception e) {
            log.error("获取服务器监控数据失败: {}", e.getMessage(), e);
            return null;
        }
    }
}
