package com.ggbond.defectdetection.controller;

import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 联盟链合约源码读取（与私有链 ContractController 完全同构，仅数据源不同）
 *
 * 数据来源：qkl(Consortium) 虚拟机内 WeBASE-Node-Manager 的 MySQL 库
 *           经宿主机 SSH 隧道 127.0.0.1:13307 -> qkl:3306 转发
 *   contract_status = 2 表示已部署成功的合约
 *   contract_source 是 base64 编码的 Solidity 源码，解回 UTF-8 才能读
 *   contract_abi 是明文 JSON，bytecode_bin 是十六进制
 *
 * 只读，不写任何东西。
 */
@RestController
@RequestMapping("/contract2")
@Slf4j
public class Contract2Controller {

    @Value("${webase.consortium.mysql.url:jdbc:mysql://127.0.0.1:13307/webasenodemanager?useUnicode=true&characterEncoding=utf-8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai}")
    private String url;

    @Value("${webase.consortium.mysql.username:root}")
    private String username;

    @Value("${webase.consortium.mysql.password:}")
    private String password;

    @Value("${webase.consortium.chain-name:三群组八节点联盟链}")
    private String chainName;

    @Value("${webase.consortium.chain-host:192.168.1.3:5000}")
    private String chainHost;

    private static final String COLUMNS =
            "contract_id, contract_name, contract_path, contract_address, deploy_time, "
          + "contract_source, contract_abi, bytecode_bin, deploy_user_name, group_id, contract_status";

    /** 联盟链合约清单（不带源码正文，避免一次拉几十 MB） */
    @GetMapping("/list")
    public Result list() {
        long t0 = System.currentTimeMillis();
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM tb_contract WHERE contract_status = 2 ORDER BY contract_id DESC";
        try (Connection conn = open();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String source = decodeSource(rs.getString("contract_source"));
                String abi = safe(rs.getString("contract_abi"));
                String bin = safe(rs.getString("bytecode_bin"));

                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getInt("contract_id"));
                m.put("name", safe(rs.getString("contract_name")));
                m.put("path", safe(rs.getString("contract_path")));
                m.put("address", safe(rs.getString("contract_address")));
                m.put("deployTime", fmtTime(rs.getTimestamp("deploy_time")));
                m.put("deployUser", safe(rs.getString("deploy_user_name")));
                m.put("groupId", rs.getInt("group_id"));
                m.put("lineCount", source.isEmpty() ? 0 : source.split("\n", -1).length);
                m.put("sourceBytes", source.getBytes(StandardCharsets.UTF_8).length);
                m.put("abiMethods", countAbiMethods(abi));
                m.put("bytecodeBytes", bin.isEmpty() ? 0 : bin.length() / 2);
                list.add(m);
            }
        } catch (Exception e) {
            log.error("读取联盟链合约清单失败: {}", e.getMessage(), e);
            return Result.fail("读取联盟链合约清单失败：" + e.getMessage());
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("chainName", chainName);
        data.put("chainHost", chainHost);
        data.put("database", "webasenodemanager.tb_contract (consortium)");
        data.put("filter", "contract_status = 2");
        data.put("total", list.size());
        data.put("costMs", System.currentTimeMillis() - t0);
        data.put("contracts", list);
        return Result.success("读取成功，共 " + list.size() + " 个已部署联盟链合约", data);
    }

    /** 单个联盟链合约的完整内容：源码 + ABI + 字节码 */
    @GetMapping("/detail/{id}")
    public Result detail(@PathVariable("id") int id) {
        String sql = "SELECT " + COLUMNS + " FROM tb_contract WHERE contract_id = ? AND contract_status = 2";
        try (Connection conn = open();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Result.fail("联盟链合约不存在或未部署成功：id=" + id);
                }
                String source = decodeSource(rs.getString("contract_source"));
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getInt("contract_id"));
                m.put("name", safe(rs.getString("contract_name")));
                m.put("path", safe(rs.getString("contract_path")));
                m.put("address", safe(rs.getString("contract_address")));
                m.put("deployTime", fmtTime(rs.getTimestamp("deploy_time")));
                m.put("deployUser", safe(rs.getString("deploy_user_name")));
                m.put("groupId", rs.getInt("group_id"));
                m.put("source", source);
                m.put("lineCount", source.isEmpty() ? 0 : source.split("\n", -1).length);
                m.put("abi", prettyAbi(safe(rs.getString("contract_abi"))));
                m.put("bytecode", safe(rs.getString("bytecode_bin")));
                return Result.success("ok", m);
            }
        } catch (Exception e) {
            log.error("读取联盟链合约 {} 失败: {}", id, e.getMessage(), e);
            return Result.fail("读取联盟链合约失败：" + e.getMessage());
        }
    }

    private Connection open() throws Exception {
        Class.forName("com.mysql.cj.jdbc.Driver");
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * contract_source 是 base64，解回 UTF-8 才是 Solidity 源码。
     * 万一碰到已经是明文的记录（手工导入的），直接返回原文。
     */
    private String decodeSource(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("pragma") || trimmed.startsWith("//") || trimmed.contains("contract ")) {
            return raw;
        }
        try {
            byte[] bytes = Base64.getMimeDecoder().decode(trimmed.replaceAll("\\s", ""));
            String text = new String(bytes, StandardCharsets.UTF_8);
            if (text.indexOf('\uFFFD') >= 0) {
                return raw;
            }
            return text;
        } catch (IllegalArgumentException e) {
            log.warn("联盟链 contract_source 不是合法 base64，按明文处理");
            return raw;
        }
    }

    private String prettyAbi(String abi) {
        if (abi == null || abi.isEmpty()) {
            return "[]";
        }
        String t = abi.trim();
        if (!t.startsWith("[")) {
            return t;
        }
        return t.replace("},{", "},\n{").replace("[{", "[\n{").replace("}]", "}\n]");
    }

    private int countAbiMethods(String abi) {
        if (abi == null || abi.isEmpty()) {
            return 0;
        }
        int n = 0;
        int idx = abi.indexOf("\"type\":\"function\"");
        while (idx >= 0) {
            n++;
            idx = abi.indexOf("\"type\":\"function\"", idx + 1);
        }
        return n;
    }

    private String fmtTime(Timestamp ts) {
        return ts == null ? "" : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(ts);
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }
}
