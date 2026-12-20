package com.ggbond.defectdetection.agent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 扣子（Coze）开放平台配置。
 *
 * <p>对应 application.yaml 中的 coze.* 配置：
 * <pre>
 * coze:
 *   base-url: https://api.coze.cn
 *   token: "pat_xxx"        # 扣子个人访问令牌（PAT）
 *   bots:
 *     E1: "73xxxx"          # 智能体编号 -> 扣子 bot_id
 *     B1: "74xxxx"
 * </pre>
 *
 * <p>token 为空时，智能体广场以"静态演示"模式运行，前端会提示尚未配置。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "coze")
public class CozeProperties {

    /**
     * 扣子 API 基础地址：国内版 https://api.coze.cn ，国际版 https://api.coze.com
     */
    private String baseUrl = "https://api.coze.cn";

    /**
     * 扣子访问令牌（PAT 或 OAuth access_token）。为空表示未接入。
     */
    private String token = "";

    /**
     * 智能体编号（E1/B1 等） -> 扣子 bot_id 映射。
     */
    private Map<String, String> bots = new LinkedHashMap<>();

    /**
     * 单次对话总超时（毫秒），含轮询等待。
     */
    private long timeoutMs = 60000L;

    /**
     * 轮询会话状态的间隔（毫秒）。
     */
    private long pollIntervalMs = 1000L;
}
