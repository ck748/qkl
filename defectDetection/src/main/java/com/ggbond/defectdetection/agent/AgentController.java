package com.ggbond.defectdetection.agent;

import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 智能体广场接口（对接扣子 Coze 开放平台）。
 *
 * <p>双路径映射：{@code /api/agent}（直连）与 {@code /agent}（前端 devServer 代理会剥离 /api 前缀）。
 *
 * <p>智能体本体在扣子端创建与编排，本服务只做「智能体编号 -> bot_id」转发：
 * <ul>
 *   <li>{@code GET  /config} 是否已配置扣子令牌、已配置哪些智能体</li>
 *   <li>{@code GET  /agents} 已配置 bot_id 的智能体编号列表</li>
 *   <li>{@code POST /chat}   向指定智能体发送消息并取回回复</li>
 * </ul>
 */
@RestController
@RequestMapping({"/api/agent", "/agent"})
@Slf4j
public class AgentController {

    @Autowired
    private CozeClient cozeClient;

    /**
     * 扣子接入状态：前端据此切换「静态演示」与「真实调用」提示。
     */
    @GetMapping("/config")
    public Result config() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("configured", cozeClient.isConfigured());
        data.put("baseUrl", cozeClient.baseUrl());
        data.put("agents", cozeClient.configuredAgents());
        return Result.success("获取智能体配置成功", data);
    }

    /**
     * 已配置 bot_id 的智能体编号列表。
     */
    @GetMapping("/agents")
    public Result agents() {
        return Result.success("获取智能体列表成功", cozeClient.configuredAgents());
    }

    /**
     * 调用扣子端智能体。
     *
     * @param body {agentId: 智能体编号, message: 用户输入, userId: 调用方标识(可选)}
     */
    @PostMapping("/chat")
    public Result chat(@RequestBody Map<String, Object> body) {
        String agentId = body == null ? null : str(body.get("agentId"));
        String message = body == null ? null : str(body.get("message"));
        String userId = body == null ? null : str(body.get("userId"));

        if (!StringUtils.hasText(agentId)) {
            return Result.fail("agentId 不能为空");
        }
        if (!StringUtils.hasText(message)) {
            return Result.fail("message 不能为空");
        }
        try {
            Map<String, Object> data = cozeClient.chat(agentId, message, userId);
            return Result.success("调用智能体成功", data);
        } catch (IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        } catch (IllegalStateException e) {
            log.warn("扣子调用失败 agentId={} : {}", agentId, e.getMessage());
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            log.error("扣子调用异常 agentId={}", agentId, e);
            return Result.fail("扣子接口调用异常：" + e.getMessage());
        }
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}
