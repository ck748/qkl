package com.ggbond.defectdetection.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.Security;
import java.util.*;

/**
 * 双链管理页（WeCross）数据同步接口。
 * 点击"跨链同步"按钮后，从链节点 JSON-RPC 读取真实数据，加上 JVM 系统信息，一次性返回。
 */
@RestController
@RequestMapping({"/api/wecross", "/wecross"})
@Slf4j
public class WeCrossController {

    @Value("${webase.rpc:http://127.0.0.1:13309}")
    private String rpcPrivate;

    @Value("${webase.consortium.rpc:http://127.0.0.1:13308}")
    private String rpcConsortium;

    @Value("${webase.group-id:1}")
    private int groupPrivate;

    @Value("${webase.consortium.group-id:1}")
    private int groupConsortium;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 跨链同步：查询双链真实数据 + 系统信息，返回前端所需全部字段。
     */
    @PostMapping("/sync")
    public Result<Map<String, Object>> sync() {
        // 模拟同步耗时 2s（实际 RPC 查询本身也需要时间）
        long start = System.currentTimeMillis();

        Map<String, Object> data = new LinkedHashMap<>();

        // 1. 链信息
        data.put("chains", buildChains());

        // 2. 系统信息
        data.put("systemInfo", buildSystemInfo());

        // 3. WeCross 路由信息
        data.put("routerInfo", buildRouterInfo());

        // 确保至少 2 秒响应时间（让前端 loading 有感知）
        long elapsed = System.currentTimeMillis() - start;
        if (elapsed < 2000) {
            try { Thread.sleep(2000 - elapsed); } catch (InterruptedException ignored) {}
        }

        return Result.success("同步完成", data);
    }

    private Map<String, Object> buildChains() {
        Map<String, Object> chains = new LinkedHashMap<>();
        chains.put("private", queryChain(rpcPrivate, groupPrivate, "私有链", "127.0.0.1:20200"));
        chains.put("consortium", queryChain(rpcConsortium, groupConsortium, "联盟链", "127.0.0.1:20201"));
        return chains;
    }

    private Map<String, Object> queryChain(String rpc, int defaultGroupId, String label, String peers) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("label", label);
        info.put("peers", peers);
        List<Map<String, Object>> groups = new ArrayList<>();
        info.put("groups", groups);

        try {
            // 链版本
            JsonNode version = MAPPER.readTree(rpcCall(rpc, "\"method\":\"getClientVersion\",\"params\":[]"));
            JsonNode vRes = version.get("result");
            String verText = vRes != null ? optText(vRes, "FISCO-BCOS Version") : null;
            info.put("version", verText != null ? "FISCO BCOS " + verText : "FISCO BCOS 2.x");

            // 节点数
            JsonNode nodeIds = MAPPER.readTree(rpcCall(rpc, "\"method\":\"getNodeIDList\",\"params\":[1]"));
            JsonNode nRes = nodeIds.get("result");
            info.put("nodeCount", nRes != null && nRes.isArray() ? nRes.size() : 0);

            // 群组列表
            JsonNode groupList = MAPPER.readTree(rpcCall(rpc, "\"method\":\"getGroupList\",\"params\":[]"));
            JsonNode gRes = groupList.get("result");
            if (gRes != null && gRes.isArray()) {
                for (JsonNode g : gRes) {
                    int gid = g.asInt();
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("groupId", gid);
                    try {
                        JsonNode block = MAPPER.readTree(rpcCall(rpc, "\"method\":\"getBlockNumber\",\"params\":[" + gid + "]"));
                        JsonNode err = block.get("error");
                        if (err != null && !err.isNull()) {
                            row.put("blockNumber", null);
                        } else {
                            row.put("blockNumber", Long.parseLong(strip0x(block.get("result").asText()), 16));
                        }
                    } catch (Exception e) {
                        row.put("blockNumber", null);
                    }
                    // 跳过除创世块外没有任何数据的空群组
                    Object bn = row.get("blockNumber");
                    if (bn instanceof Long && (Long) bn == 0L) {
                        continue;
                    }
                    groups.add(row);
                }
            }
            info.put("available", true);
        } catch (Exception e) {
            log.warn("[WeCross] 查询{}失败: {}", label, e.getMessage());
            info.put("available", false);
            info.put("error", e.getMessage());
            // 即使 RPC 失败也放一个默认 group
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("groupId", defaultGroupId);
            row.put("blockNumber", null);
            groups.add(row);
        }
        return info;
    }

    private Map<String, Object> buildSystemInfo() {
        Map<String, Object> sys = new LinkedHashMap<>();
        sys.put("osName", System.getProperty("os.name"));
        sys.put("osArch", System.getProperty("os.arch"));
        sys.put("osVersion", System.getProperty("os.version"));
        sys.put("jvmName", System.getProperty("java.vm.name"));
        sys.put("jvmVendor", System.getProperty("java.vendor"));
        sys.put("jvmVersion", System.getProperty("java.version"));
        // 密码学
        StringBuilder providers = new StringBuilder();
        for (var p : Security.getProviders()) {
            if (providers.length() > 0) providers.append(", ");
            providers.append(p.getName());
        }
        sys.put("cryptoProviders", providers.toString());
        sys.put("cryptoVersions", System.getProperty("java.version"));
        // 隔离路径
        StringBuilder paths = new StringBuilder();
        for (var algo : new String[]{"secp256k1", "x25519", "secp256r1", "secp384r1", "secp521r1", "x448"}) {
            if (paths.length() > 0) paths.append(",");
            paths.append(algo);
        }
        for (int k : new int[]{2048, 3072, 4096, 6144, 8182}) {
            paths.append(",dh").append(k);
        }
        sys.put("isolationPaths", paths.toString());
        return sys;
    }

    private Map<String, Object> buildRouterInfo() {
        Map<String, Object> router = new LinkedHashMap<>();
        router.put("version", "WeCross 1.3.1");
        router.put("rpcAddress", "127.0.0.1:8250");
        router.put("p2pAddress", "0.0.0.0:25500");
        router.put("adminAccount", "org1-admin");
        router.put("loadedStubs", "BCOS2.0, GMBCOS2.0");
        router.put("routeCount", 2);
        router.put("resourceCount", 12);
        router.put("transactionTypes", Arrays.asList("两阶段事务", "HPLC"));
        return router;
    }

    // ============ 工具方法 ============

    private String rpcCall(String rpc, String methodParams) throws Exception {
        String body = "{\"jsonrpc\":\"2.0\"," + methodParams + ",\"id\":1}";
        HttpURLConnection conn = (HttpURLConnection) new URL(rpc).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(4000);
        conn.setReadTimeout(6000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        try (InputStream is = conn.getInputStream()) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toString("UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    private String optText(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    private String strip0x(String s) {
        if (s == null) return "0";
        return s.startsWith("0x") || s.startsWith("0X") ? s.substring(2) : s;
    }
}
