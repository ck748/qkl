package com.ggbond.defectdetection.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 扣子（Coze）开放平台 v3 对话客户端。
 *
 * <p>调用链路（与扣子官方文档一致）：
 * <ol>
 *   <li>{@code POST /v3/chat} 发起非流式会话，拿到 chat_id / conversation_id</li>
 *   <li>{@code GET  /v3/chat/retrieve} 轮询会话状态直到 completed</li>
 *   <li>{@code GET  /v3/chat/message/list} 取回智能体回复（type=answer）</li>
 * </ol>
 *
 * <p>智能体在扣子端创建，本类只负责按「智能体编号 -> bot_id」映射把请求转发过去。
 */
@Slf4j
@Service
public class CozeClient {

    private final CozeProperties props;

    private final RestTemplate restTemplate;

    public CozeClient(CozeProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * 是否已配置扣子令牌（未配置时广场走静态演示）。
     */
    public boolean isConfigured() {
        return StringUtils.hasText(props.getToken());
    }

    /**
     * 已配置 bot_id 的智能体编号列表。
     */
    public List<String> configuredAgents() {
        List<String> list = new ArrayList<>();
        if (props.getBots() == null) {
            return list;
        }
        props.getBots().forEach((k, v) -> {
            if (StringUtils.hasText(v)) {
                list.add(k);
            }
        });
        Collections.sort(list);
        return list;
    }

    /**
     * 取智能体编号对应的扣子 bot_id，未配置返回 null。
     */
    public String botIdOf(String agentId) {
        if (!StringUtils.hasText(agentId) || props.getBots() == null) {
            return null;
        }
        String botId = props.getBots().get(agentId.trim().toUpperCase());
        return StringUtils.hasText(botId) ? botId.trim() : null;
    }

    public String baseUrl() {
        return props.getBaseUrl();
    }

    /**
     * 与指定智能体（扣子 bot）对话一次，返回智能体回复文本。
     *
     * @param agentId 智能体编号，如 E1 / B1
     * @param message 用户输入
     * @param userId  调用方标识，扣子侧用于会话隔离
     * @return {agentId, botId, chatId, conversationId, answer, status}
     */
    public Map<String, Object> chat(String agentId, String message, String userId) {
        if (!isConfigured()) {
            throw new IllegalStateException("扣子 API 尚未配置（coze.token 为空），当前为静态演示");
        }
        if (!StringUtils.hasText(message)) {
            throw new IllegalArgumentException("message 不能为空");
        }
        String botId = botIdOf(agentId);
        if (botId == null) {
            throw new IllegalStateException("智能体 " + agentId + " 未配置扣子 bot_id（coze.bots." + agentId + "）");
        }

        String base = trimSlash(props.getBaseUrl());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(props.getToken().trim());

        // 1) 发起会话
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("role", "user");
        msg.put("content", message);
        msg.put("content_type", "text");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bot_id", botId);
        body.put("user_id", StringUtils.hasText(userId) ? userId.trim() : "web-user");
        body.put("stream", false);
        body.put("auto_save_history", true);
        body.put("additional_messages", Collections.singletonList(msg));

        Map<String, Object> data = dataMap(callApi(base + "/v3/chat", HttpMethod.POST, new HttpEntity<>(body, headers), null));
        String chatId = str(data.get("id"));
        String conversationId = str(data.get("conversation_id"));
        if (!StringUtils.hasText(chatId)) {
            throw new IllegalStateException("扣子未返回 chat_id：" + data);
        }

        // 2) 轮询会话状态
        long deadline = System.currentTimeMillis() + Math.max(props.getTimeoutMs(), 1000L);
        String status = str(data.get("status"));
        while (!"completed".equals(status)) {
            if ("failed".equals(status) || "requires_action".equals(status) || "canceled".equals(status)) {
                throw new IllegalStateException("扣子会话未完成，status=" + status + "，last_error=" + data.get("last_error"));
            }
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("扣子响应超时（" + props.getTimeoutMs() + "ms），chat_id=" + chatId);
            }
            sleep(Math.max(props.getPollIntervalMs(), 200L));
            data = dataMap(callApi(base + "/v3/chat/retrieve", HttpMethod.GET, new HttpEntity<>(headers), new String[]{"chat_id", chatId, "conversation_id", conversationId}));
            status = str(data.get("status"));
        }

        // 3) 取回复
        List<Object> messages = dataList(callApi(base + "/v3/chat/message/list", HttpMethod.GET, new HttpEntity<>(headers), new String[]{"chat_id", chatId, "conversation_id", conversationId}));
        String answer = extractAnswer(messages);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("agentId", agentId);
        result.put("botId", botId);
        result.put("chatId", chatId);
        result.put("conversationId", conversationId);
        result.put("status", status);
        result.put("answer", answer);
        return result;
    }

    /**
     * 统一发起请求并校验扣子业务码（code == 0），返回完整响应体。
     */
    private Map<String, Object> callApi(String url, HttpMethod method, HttpEntity<?> entity, String[] query) {
        String full = url;
        if (query != null && query.length > 0) {
            UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(url);
            for (int i = 0; i + 1 < query.length; i += 2) {
                if (StringUtils.hasText(query[i + 1])) {
                    builder.queryParam(query[i], query[i + 1]);
                }
            }
            full = builder.build().encode().toUriString();
        }
        ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                full, method, entity, new ParameterizedTypeReference<Map<String, Object>>() {
                });
        Map<String, Object> body = resp.getBody();
        if (body == null) {
            throw new IllegalStateException("扣子返回空响应：" + url);
        }
        Object code = body.get("code");
        if (code != null && !"0".equals(String.valueOf(code))) {
            throw new IllegalStateException("扣子接口返回错误 code=" + code + "，msg=" + body.get("msg"));
        }
        return body;
    }

    /**
     * 取响应体中的 data 对象（chat / retrieve 接口）。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> dataMap(Map<String, Object> body) {
        Object data = body == null ? null : body.get("data");
        if (data instanceof Map) {
            return (Map<String, Object>) data;
        }
        return new LinkedHashMap<>();
    }

    /**
     * 取响应体中的 data 数组（message/list 接口）。
     */
    @SuppressWarnings("unchecked")
    private List<Object> dataList(Map<String, Object> body) {
        Object data = body == null ? null : body.get("data");
        if (data instanceof List) {
            return (List<Object>) data;
        }
        return new ArrayList<>();
    }

    /**
     * 从 message/list 结果中取回复内容。
     * 智能体绑定知识库后会先返回一条 content_type=card 的知识引用卡片，需跳过才能拿到真正的文本回答。
     */
    @SuppressWarnings("unchecked")
    private String extractAnswer(List<Object> messages) {
        if (messages == null) {
            return "";
        }
        String fallback = null;
        for (Object item : messages) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> m = (Map<String, Object>) item;
            String type = str(m.get("type"));
            if (type != null && !"answer".equals(type)) {
                continue;
            }
            String content = str(m.get("content"));
            if (!StringUtils.hasText(content)) {
                continue;
            }
            String contentType = str(m.get("content_type"));
            if (contentType == null || "text".equalsIgnoreCase(contentType)) {
                return content;
            }
            if (fallback == null) {
                fallback = content;
            }
        }
        return fallback == null ? "" : fallback;
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private String trimSlash(String url) {
        String u = StringUtils.hasText(url) ? url.trim() : "https://api.coze.cn";
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("扣子轮询被中断", e);
        }
    }
}
