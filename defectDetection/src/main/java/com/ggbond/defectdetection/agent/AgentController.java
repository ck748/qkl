package com.ggbond.defectdetection.agent;

import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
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
 *   <li>{@code GET  /code/tree} 可附加到对话的项目代码文件清单</li>
 *   <li>{@code GET  /code/file} 预览单个文件（自动脱敏）</li>
 *   <li>{@code POST /chat}   向指定智能体发送消息并取回回复（可附带项目代码上下文）</li>
 * </ul>
 */
@RestController
@RequestMapping({"/api/agent", "/agent"})
@Slf4j
public class AgentController {

    @Autowired
    private CozeClient cozeClient;

    @Autowired
    private AgentCodeService agentCodeService;

    /** 代码上下文开关：false 时不附带本地代码（改用扣子知识库检索） */
    @Value("${agent.code-context-enabled:false}")
    private boolean codeContextEnabled;

    /**
     * 知识库模式消息前缀：给扣子知识库检索补充项目名上下文（泛问也能命中《00-项目接口总览》），
     * 并约束回答只依据知识库，避免无召回时调用联网搜索/拿 Dify 等第三方接口冒充本项目。
     */
    private static final String KB_CONTEXT_PREFIX =
            "【项目上下文】本项目为 DefectDetection（汽车半轴多模态跨链追溯AI诊断系统）。"
                    + "回答本项目接口、代码、配置问题时，必须优先依据知识库检索到的项目内容并标注出处；"
                    + "被问项目有哪些接口时，依据《00-项目接口总览》列出全部 Controller；"
                    + "知识库未检索到时直接说明，不要联网搜索或用 Dify 等第三方产品接口冒充本项目内容。\n【用户消息】\n";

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
     * 可附加到对话的项目代码文件清单（相对路径）。
     */
    @GetMapping("/code/tree")
    public Result codeTree() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("root", agentCodeService.root().toString());
        data.put("files", agentCodeService.listFiles());
        return Result.success("获取项目文件清单成功", data);
    }

    /**
     * 按关键词自动检索相关项目文件（调试/验证用）。
     */
    @GetMapping("/code/search")
    public Result codeSearch(@RequestParam("q") String q,
                             @RequestParam(value = "limit", defaultValue = "8") int limit) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("query", q);
        data.put("files", agentCodeService.search(q, Math.max(1, Math.min(limit, 30))));
        return Result.success("检索完成", data);
    }

    /**
     * 预览单个项目文件（只读、自动脱敏、超长截断）。
     */
    @GetMapping("/code/file")
    public Result codeFile(@RequestParam("path") String path) {
        try {
            return Result.success("读取文件成功", agentCodeService.readFile(path));
        } catch (IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            return Result.fail("读取文件失败：" + e.getMessage());
        }
    }

    /**
     * 调用扣子端智能体。
     *
     * @param body {agentId: 智能体编号, message: 用户输入, userId: 调用方标识(可选),
     *             files: 额外指定的项目文件相对路径数组(可选，不传则只靠自动检索)}
     */
    @PostMapping("/chat")
    public Result chat(@RequestBody Map<String, Object> body) {
        String agentId = body == null ? null : str(body.get("agentId"));
        String message = body == null ? null : str(body.get("message"));
        String userId = body == null ? null : str(body.get("userId"));
        List<String> files = body == null ? null : strList(body.get("files"));

        if (!StringUtils.hasText(agentId)) {
            return Result.fail("agentId 不能为空");
        }
        if (!StringUtils.hasText(message)) {
            return Result.fail("message 不能为空");
        }
        try {
            String finalMessage = message;
            Map<String, Object> ctx = null;
            // 代码上下文开关：开启或显式传 files 时才附带本地代码，否则由扣子知识库提供代码检索
            if (codeContextEnabled || (files != null && !files.isEmpty())) {
                ctx = agentCodeService.buildContext(message, files);
                String ctxText = String.valueOf(ctx.get("context"));
                finalMessage = ctxText + "\n【用户消息】\n" + message;
            } else {
                finalMessage = KB_CONTEXT_PREFIX + message;
            }
            Map<String, Object> data = cozeClient.chat(agentId, finalMessage, userId);
            if (ctx != null) {
                data.put("attachedFiles", ctx.get("attached"));
                data.put("autoFiles", ctx.get("autoFiles"));
                data.put("contextChars", ctx.get("chars"));
            }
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

    /**
     * 兼容数组（前端）与逗号分隔字符串两种传参形式。
     */
    private List<String> strList(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof Collection) {
            for (Object it : (Collection<?>) o) {
                if (it != null && StringUtils.hasText(String.valueOf(it))) {
                    out.add(String.valueOf(it).trim());
                }
            }
        } else if (o instanceof String && StringUtils.hasText((String) o)) {
            for (String s : ((String) o).split(",")) {
                if (StringUtils.hasText(s)) {
                    out.add(s.trim());
                }
            }
        }
        return out;
    }
}
