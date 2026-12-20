package com.ggbond.defectdetection.agent;

import com.ggbond.defectdetection.common.Result;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 智能体广场后端接口冒烟测试（不依赖 Spring 容器、不访问外网）。
 */
class AgentControllerSmokeTest {

    private AgentController controller(CozeProperties props) {
        AgentController controller = new AgentController();
        ReflectionTestUtils.setField(controller, "cozeClient", new CozeClient(props));
        return controller;
    }

    @Test
    void configWhenTokenEmpty() {
        Result result = controller(new CozeProperties()).config();
        assertEquals(200, result.getCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) result.getData();
        assertEquals(Boolean.FALSE, data.get("configured"));
        assertEquals(0, ((List<?>) data.get("agents")).size());
    }

    @Test
    void chatWithoutTokenReturnsHint() {
        Map<String, Object> body = new HashMap<>();
        body.put("agentId", "B1");
        body.put("message", "帮我看看这个划痕");
        Result result = controller(new CozeProperties()).chat(body);
        assertEquals(201, result.getCode());
        assertTrue(result.getMessage().contains("尚未配置"));
    }

    @Test
    void chatWithUnknownBotReturnsHint() {
        CozeProperties props = new CozeProperties();
        props.setToken("pat_smoke_test");
        Map<String, String> bots = new HashMap<>();
        bots.put("B1", "7300000000000000000");
        props.setBots(bots);

        CozeClient client = new CozeClient(props);
        assertTrue(client.isConfigured());
        assertEquals("7300000000000000000", client.botIdOf("b1"));
        assertNull(client.botIdOf("B2"));
        assertEquals(1, client.configuredAgents().size());

        AgentController controller = new AgentController();
        ReflectionTestUtils.setField(controller, "cozeClient", client);
        Map<String, Object> body = new HashMap<>();
        body.put("agentId", "B2");
        body.put("message", "hi");
        Result result = controller.chat(body);
        assertEquals(201, result.getCode());
        assertTrue(result.getMessage().contains("未配置扣子 bot_id"));
    }

    @Test
    void emptyParamsRejected() {
        AgentController controller = controller(new CozeProperties());
        Result noAgent = controller.chat(new HashMap<>());
        assertEquals(201, noAgent.getCode());
        assertTrue(noAgent.getMessage().contains("agentId"));

        Map<String, Object> body = new HashMap<>();
        body.put("agentId", "B1");
        Result noMessage = controller.chat(body);
        assertEquals(201, noMessage.getCode());
        assertTrue(noMessage.getMessage().contains("message"));
    }
}
