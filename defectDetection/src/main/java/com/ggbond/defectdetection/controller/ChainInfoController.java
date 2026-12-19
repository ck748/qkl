package com.ggbond.defectdetection.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ggbond.defectdetection.chain.common.AbstractChainClientProvider;
import com.ggbond.defectdetection.chain.common.ConsortiumChainClientProvider;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 链上实时信息（区块高度 / 交易数 / 最新区块哈希 / 最新区块时间）
 *
 * 私有链：qkl2(Private) 虚拟机 fisco-bcos JSON-RPC 8545
 *          经宿主机 SSH 隧道 127.0.0.1:13309 转发  → /contract/chaininfo
 * 联盟链：qkl(Consortium) 虚拟机 fisco-bcos JSON-RPC 8545
 *          经宿主机 SSH 隧道 127.0.0.1:13308 转发  → /contract2/chaininfo
 *
 * 只读，不写任何东西。
 */
@RestController
@Slf4j
public class ChainInfoController {

    /** 私有链 RPC（qkl2） */
    @Value("${webase.rpc:http://127.0.0.1:13309}")
    private String rpcPrivate;

    /** 联盟链 RPC（qkl） */
    @Value("${webase.consortium.rpc:http://127.0.0.1:13308}")
    private String rpcConsortium;

    @Value("${webase.group-id:1}")
    private int groupPrivate;

    @Value("${webase.consortium.group-id:1}")
    private int groupConsortium;

    @Autowired
    private PrivateChainClientProvider privateChain;

    @Autowired
    private ConsortiumChainClientProvider consortiumChain;

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    /** 私有链区块信息 */
    @GetMapping("/contract/chaininfo")
    public Result chainInfoPrivate() {
        return buildChainInfo(rpcPrivate, groupPrivate, "私有链");
    }

    /** 联盟链区块信息 */
    @GetMapping("/contract2/chaininfo")
    public Result chainInfoConsortium() {
        return buildChainInfo(rpcConsortium, groupConsortium, "联盟链");
    }

    /** 公共实现：探 RPC 拿块高/交易/最新区块哈希与时间，统一组装返回 */
    private Result buildChainInfo(String rpc, int groupId, String label) {
        Map<String, Object> data = new LinkedHashMap<>();
        try {
            long t0 = System.currentTimeMillis();

            String blockHex = rpcCall(rpc, groupId, "getBlockNumber");
            long blockNumber = Long.parseLong(strip0x(blockHex), 16);
            data.put("blockNumber", blockNumber);

            // getTotalTransactionCount 返回 {blockNumber, failedTxSum, txSum}（均十六进制）
            JsonNode txc = MAPPER.readTree(rpcCallJ(rpc, groupId, "getTotalTransactionCount")).get("result");
            long txTotal = Long.parseLong(strip0x(txc.get("txSum").asText()), 16);
            long txFailed = Long.parseLong(strip0x(txc.get("failedTxSum").asText()), 16);
            data.put("txTotal", txTotal);
            data.put("txFailed", txFailed);
            data.put("txSuccess", Math.max(0, txTotal - txFailed));

            // 最新区块详情：哈希 + 区块时间（FISCO BCOS 的 getBlockByNumber 参数为
            // [groupID, blockNumber, withTransactions]，blockNumber 用十进制/十六进制字符串）
            String blockJson = rpcCallWithParams(rpc,
                    "\"method\":\"getBlockByNumber\",\"params\":[" + groupId + ",\"" + blockNumber + "\",false]");
            JsonNode block = MAPPER.readTree(blockJson).get("result");
            if (block != null && !block.isNull()) {
                String hash = text(block, "hash");
                data.put("latestBlockHash", hash);

                // timestamp 是毫秒级十六进制字符串
                String tsHex = text(block, "timestamp");
                if (tsHex != null && !tsHex.isEmpty()) {
                    long tsMs = Long.parseLong(strip0x(tsHex), 16);
                    data.put("latestBlockTimestamp", tsMs);
                    data.put("latestBlockTime", TIME_FMT.format(new Date(tsMs)));
                }
            }

            data.put("groupId", groupId);
            data.put("rpc", rpc.replace("http://", ""));
            data.put("costMs", System.currentTimeMillis() - t0);
            return Result.success("ok", data);
        } catch (Exception e) {
            log.error("读取{}区块信息失败: {}", label, e.getMessage(), e);
            return Result.fail("读取" + label + "区块信息失败：" + e.getMessage());
        }
    }

    /**
     * 双链管理页：每条链的群组列表、各群组区块高度、链节点数与链版本。
     * 全部数值来自链节点实时查询，节点不可达时返回 available=false 与错误原因，不返回假数据。
     */
    @GetMapping({"/api/chain/groups", "/chain/groups"})
    public Result chainGroups() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("private", buildChainGroups(rpcPrivate, privateChain));
        data.put("consortium", buildChainGroups(rpcConsortium, consortiumChain));
        return Result.success("获取链群组信息成功", data);
    }

    private Map<String, Object> buildChainGroups(String rpc, AbstractChainClientProvider provider) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("label", provider.chainLabel());
        out.put("peers", provider.getPeers());
        List<Map<String, Object>> groups = new ArrayList<>();
        out.put("groups", groups);
        try {
            JsonNode version = MAPPER.readTree(rpcCallWithParams(rpc, methodParams("getClientVersion", "[]"))).get("result");
            String versionText = version == null ? null : text(version, "FISCO-BCOS Version");
            out.put("version", versionText == null ? null : "FISCO BCOS " + versionText);

            JsonNode nodeIds = MAPPER.readTree(rpcCallWithParams(rpc, methodParams("getNodeIDList", "[1]"))).get("result");
            out.put("nodeCount", nodeIds == null || !nodeIds.isArray() ? 0 : nodeIds.size());

            JsonNode groupList = MAPPER.readTree(rpcCallWithParams(rpc, methodParams("getGroupList", "[]"))).get("result");
            if (groupList != null && groupList.isArray()) {
                for (JsonNode group : groupList) {
                    int groupId = group.asInt();
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("groupId", groupId);
                    JsonNode block = MAPPER.readTree(rpcCallWithParams(rpc, methodParams("getBlockNumber", "[" + groupId + "]")));
                    JsonNode error = block.get("error");
                    if (error != null && !error.isNull()) {
                        row.put("blockNumber", null);
                        row.put("error", error.toString());
                    } else {
                        row.put("blockNumber", Long.parseLong(strip0x(block.get("result").asText()), 16));
                    }
                    groups.add(row);
                }
            }
            out.put("available", true);
        } catch (Exception e) {
            log.error("读取{}群组信息失败: {}", provider.chainLabel(), e.getMessage(), e);
            out.put("available", false);
            out.put("error", e.getMessage());
        }
        return out;
    }

    /** 拼 JSON-RPC 的 method/params 片段 */
    private String methodParams(String method, String params) {
        char q = (char) 34;
        return q + "method" + q + ":" + q + method + q + "," + q + "params" + q + ":" + params;
    }

    private String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    /** 调 JSON-RPC，返回 result 字符串（如 "0x6f"） */
    private String rpcCall(String rpc, int groupId, String method) throws Exception {
        JsonNode j = MAPPER.readTree(rpcCallJ(rpc, groupId, method));
        JsonNode err = j.get("error");
        if (err != null && !err.isNull()) {
            throw new IllegalStateException("RPC 错误：" + err.toString());
        }
        JsonNode res = j.get("result");
        return res == null ? null : res.asText();
    }

    /** 调 JSON-RPC，返回完整响应 JSON 字符串 */
    private String rpcCallJ(String rpc, int groupId, String method) throws Exception {
        return rpcCallWithParams(rpc,
                "\"method\":\"" + method + "\",\"params\":[" + groupId + "]");
    }

    /** 调 JSON-RPC，method/params 片段由调用方拼好 */
    private String rpcCallWithParams(String rpc, String methodParams) throws Exception {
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

    private String strip0x(String s) {
        if (s == null) {
            return "0";
        }
        return s.startsWith("0x") || s.startsWith("0X") ? s.substring(2) : s;
    }
}
