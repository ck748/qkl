package com.ggbond.defectdetection.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合约源码编辑：保存 / 编译 / 部署
 *
 * 保存：直接改 WeBASE-Node-Manager 的 tb_contract.contract_source（base64）。
 *      WeBASE 官方接口拒绝修改已部署合约（deployed contract cannot be modified），
 *      而 WeBASE 页面读的就是这张表，所以直写数据库即可同步，链上合约不受影响。
 *
 * 编译：宿主机 solc（WeBASE-Front 自带只有 0.4.25，编不了 ^0.6.0 的合约）。
 *
 * 部署：调 WeBASE-Front 的 contract/deployWithSign，由 WeBASE-Sign 用已有部署私钥签名，
 *      成功后把新地址 / abi / bin 写回 tb_contract。部署是新交易，会产生新区块。
 */
@RestController
@RequestMapping("/contract")
@Slf4j
public class ContractEditController {

    @Value("${webase.mysql.url:jdbc:mysql://127.0.0.1:13306/webasenodemanager?useUnicode=true&characterEncoding=utf-8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai}")
    private String url;

    @Value("${webase.mysql.username:root}")
    private String username;

    @Value("${webase.mysql.password:}")
    private String password;

    /** WeBASE-Front（qkl2 内 5002），经 front-qkl2-tunnel.service 转发到宿主机 15002 */
    @Value("${webase.front.url:http://127.0.0.1:15002/WeBASE-Front}")
    private String frontUrl;

    /** 部署签名用户在 WeBASE-Sign 里的 id（tb_user.sign_user_id） */
    @Value("${webase.sign-user-id:}")
    private String signUserId;

    @Value("${webase.deploy-account:admin}")
    private String deployAccount;

    @Value("${webase.solc-dir:/root/.solc-select/artifacts}")
    private String solcDir;

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern PRAGMA = Pattern.compile("pragma\\s+solidity\\s+([^;]+);");
    private static final Pattern VERSION = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)");
    private static final String[] SOLC_VERSIONS = {"0.8.19", "0.6.12", "0.5.17", "0.4.26"};

    /** 保存源码：只改 WeBASE 记录，链上已部署的合约不动 */
    @PutMapping("/{id}/source")
    public Result saveSource(@PathVariable("id") int id, @RequestBody Map<String, String> body) {
        String source = body == null ? null : body.get("source");
        if (source == null || source.trim().isEmpty()) {
            return Result.fail("源码不能为空");
        }
        String sql = "UPDATE tb_contract SET contract_source = ?, modify_time = NOW() WHERE contract_id = ?";
        try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Base64.getEncoder().encodeToString(source.getBytes(StandardCharsets.UTF_8)));
            ps.setInt(2, id);
            if (ps.executeUpdate() == 0) {
                return Result.fail("合约不存在：id=" + id);
            }
        } catch (Exception e) {
            log.error("保存合约 {} 源码失败: {}", id, e.getMessage(), e);
            return Result.fail("保存失败：" + e.getMessage());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("sourceBytes", source.getBytes(StandardCharsets.UTF_8).length);
        data.put("lineCount", source.split("\n", -1).length);
        return Result.success("已同步到 WeBASE 合约库，链上合约未改动", data);
    }

    /** 编译：不写库，只返回 abi / bin */
    @PostMapping("/{id}/compile")
    public Result compile(@PathVariable("id") int id, @RequestBody Map<String, String> body) {
        String source = body == null ? null : body.get("source");
        if (source == null || source.trim().isEmpty()) {
            return Result.fail("源码不能为空");
        }
        try {
            ContractRow row = loadRow(id);
            if (row == null) {
                return Result.fail("合约不存在：id=" + id);
            }
            CompileResult r = compileSource(source, row.name);
            if (!r.ok) {
                return Result.fail("编译失败", r.toMap());
            }
            return Result.success("编译成功（solc " + r.solc + "）", r.toMap());
        } catch (Exception e) {
            log.error("编译合约 {} 失败: {}", id, e.getMessage(), e);
            return Result.fail("编译失败：" + e.getMessage());
        }
    }

    /** 部署：编译 → WeBASE-Front 签名上链 → 把新地址写回 WeBASE 记录 */
    @PostMapping("/{id}/deploy")
    public Result deploy(@PathVariable("id") int id, @RequestBody DeployReq req) {
        String source = req == null ? null : req.getSource();
        if (source == null || source.trim().isEmpty()) {
            return Result.fail("源码不能为空");
        }
        List<String> params = req.getConstructorParams() == null ? new ArrayList<>() : req.getConstructorParams();
        try {
            ContractRow row = loadRow(id);
            if (row == null) {
                return Result.fail("合约不存在：id=" + id);
            }
            CompileResult r = compileSource(source, row.name);
            if (!r.ok) {
                return Result.fail("编译失败，未部署", r.toMap());
            }
            if (r.constructorInputs.size() != params.size()) {
                return Result.fail("构造函数需要 " + r.constructorInputs.size() + " 个参数，当前给了 " + params.size() + " 个");
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("user", deployAccount);
            payload.put("signUserId", signUserId);
            payload.put("contractName", row.name);
            payload.put("abiInfo", MAPPER.readValue(r.abi, List.class));
            payload.put("bytecodeBin", r.bin);
            payload.put("contractBin", r.bin);
            payload.put("contractSource", Base64.getEncoder().encodeToString(source.getBytes(StandardCharsets.UTF_8)));
            payload.put("contractPath", row.path);
            payload.put("groupId", row.groupId);
            // 不能带 contractId：Front 看到非空就走"本地合约"分支，去它自己的合约表校验 id，
            // 而这里的 id 是 Node-Manager tb_contract 的，两边不通用，会报 invalid contract id
            payload.put("funcParam", params);

            String address = parseAddress(postJson(frontUrl + "/contract/deployWithSign", MAPPER.writeValueAsString(payload)));
            if (address == null) {
                return Result.fail("部署失败：WeBASE-Front 没有返回合约地址");
            }

            String sql = "UPDATE tb_contract SET contract_source = ?, contract_abi = ?, contract_bin = ?, bytecode_bin = ?, "
                    + "contract_address = ?, contract_status = 2, deploy_time = NOW(), modify_time = NOW() WHERE contract_id = ?";
            try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, Base64.getEncoder().encodeToString(source.getBytes(StandardCharsets.UTF_8)));
                ps.setString(2, r.abi);
                ps.setString(3, r.bin);
                ps.setString(4, r.bin);
                ps.setString(5, address);
                ps.setInt(6, id);
                ps.executeUpdate();
            }

            Map<String, Object> data = r.toMap();
            data.put("address", address);
            data.put("previousAddress", row.address);
            return Result.success("部署成功，新合约地址 " + address, data);
        } catch (Exception e) {
            log.error("部署合约 {} 失败: {}", id, e.getMessage(), e);
            return Result.fail("部署失败：" + e.getMessage());
        }
    }

    public static class DeployReq {
        private String source;
        private List<String> constructorParams;

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }

        public List<String> getConstructorParams() {
            return constructorParams;
        }

        public void setConstructorParams(List<String> constructorParams) {
            this.constructorParams = constructorParams;
        }
    }

    private static class ContractRow {
        String name;
        String path;
        String address;
        int groupId;
    }

    private static class CompileResult {
        boolean ok;
        String solc = "";
        String abi = "";
        String bin = "";
        String errors = "";
        String warnings = "";
        List<Map<String, String>> constructorInputs = new ArrayList<>();

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ok", ok);
            m.put("solc", solc);
            m.put("abi", abi);
            m.put("bin", bin);
            m.put("errors", errors);
            m.put("warnings", warnings);
            m.put("constructorInputs", constructorInputs);
            return m;
        }
    }

    private ContractRow loadRow(int id) throws Exception {
        String sql = "SELECT contract_name, contract_path, contract_address, group_id FROM tb_contract WHERE contract_id = ?";
        try (Connection conn = open(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                ContractRow row = new ContractRow();
                row.name = rs.getString("contract_name");
                row.path = rs.getString("contract_path");
                row.address = rs.getString("contract_address");
                row.groupId = rs.getInt("group_id");
                return row;
            }
        }
    }

    private Connection open() throws Exception {
        Class.forName("com.mysql.cj.jdbc.Driver");
        return DriverManager.getConnection(url, username, password);
    }

    /** 按 pragma 里声明的版本优先挑 solc，其余版本作为兜底依次尝试 */
    private List<String> solcCandidates(String source) {
        List<String> order = new ArrayList<>();
        Matcher pm = PRAGMA.matcher(source);
        if (pm.find()) {
            Matcher vm = VERSION.matcher(pm.group(1));
            if (vm.find()) {
                String minor = vm.group(1) + "." + vm.group(2);
                for (String v : SOLC_VERSIONS) {
                    if (v.startsWith(minor + ".")) {
                        order.add(v);
                    }
                }
            }
        }
        for (String v : SOLC_VERSIONS) {
            if (!order.contains(v)) {
                order.add(v);
            }
        }
        return order;
    }

    private CompileResult compileSource(String source, String contractName) throws Exception {
        CompileResult result = new CompileResult();
        Path dir = Files.createTempDirectory("trace-solc");
        try {
            Path sol = dir.resolve(contractName + ".sol");
            Files.write(sol, source.getBytes(StandardCharsets.UTF_8));
            List<String> tried = new ArrayList<>();
            for (String ver : solcCandidates(source)) {
                Path bin = Paths.get(solcDir, "solc-" + ver, "solc-" + ver);
                if (!Files.isExecutable(bin)) {
                    continue;
                }
                tried.add(ver);
                Path out = dir.resolve("out.json");
                Path err = dir.resolve("err.txt");
                Process p = new ProcessBuilder(bin.toString(), "--combined-json", "abi,bin", sol.toString())
                        .redirectOutput(out.toFile())
                        .redirectError(err.toFile())
                        .start();
                if (!p.waitFor(120, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                    result.errors = "solc " + ver + " 编译超时";
                    return result;
                }
                String stderr = Files.exists(err) ? new String(Files.readAllBytes(err), StandardCharsets.UTF_8) : "";
                if (p.exitValue() != 0) {
                    // 版本不匹配就换下一个版本再试，其它错误直接报出来
                    if (stderr.contains("requires different compiler version")) {
                        continue;
                    }
                    result.solc = ver;
                    result.errors = stderr.trim();
                    return result;
                }
                JsonNode root = MAPPER.readTree(new String(Files.readAllBytes(out), StandardCharsets.UTF_8));
                JsonNode contracts = root.get("contracts");
                if (contracts == null || !contracts.fields().hasNext()) {
                    result.solc = ver;
                    result.errors = "solc 没有产出合约，请检查源码";
                    return result;
                }
                JsonNode target = null;
                List<String> names = new ArrayList<>();
                for (java.util.Iterator<String> it = contracts.fieldNames(); it.hasNext(); ) {
                    String key = it.next();
                    names.add(key.substring(key.lastIndexOf(':') + 1));
                    if (key.endsWith(":" + contractName)) {
                        target = contracts.get(key);
                    }
                }
                if (target == null && names.size() == 1) {
                    target = contracts.fields().next().getValue();
                }
                if (target == null) {
                    result.solc = ver;
                    result.errors = "源码里没有找到合约 " + contractName + "，实际包含：" + String.join("、", names);
                    return result;
                }
                result.ok = true;
                result.solc = ver;
                result.abi = target.get("abi").asText();
                result.bin = target.get("bin").asText();
                result.warnings = stderr.trim();
                result.constructorInputs = readConstructorInputs(result.abi);
                return result;
            }
            result.errors = "没有可用的 solc 版本（尝试过：" + (tried.isEmpty() ? "无" : String.join("、", tried)) + "）";
            return result;
        } finally {
            try (java.util.stream.Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception ignored) {
                        // 临时目录清理失败不影响结果
                    }
                });
            }
        }
    }

    private List<Map<String, String>> readConstructorInputs(String abi) throws Exception {
        List<Map<String, String>> inputs = new ArrayList<>();
        for (JsonNode item : MAPPER.readTree(abi)) {
            if ("constructor".equals(item.path("type").asText())) {
                for (JsonNode in : item.path("inputs")) {
                    Map<String, String> m = new LinkedHashMap<>();
                    m.put("name", in.path("name").asText(""));
                    m.put("type", in.path("type").asText(""));
                    inputs.add(m);
                }
            }
        }
        return inputs;
    }

    private String postJson(String target, String json) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(target).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(180000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json;charset=utf-8");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
        int status = conn.getResponseCode();
        InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        if (status >= 400) {
            throw new IllegalStateException("WeBASE-Front 返回 " + status + "：" + body);
        }
        return body;
    }

    /** deployWithSign 成功时直接返回地址字符串，出错时返回 JSON */
    private String parseAddress(String body) throws Exception {
        String text = body == null ? "" : body.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (text.startsWith("{")) {
            JsonNode node = MAPPER.readTree(text);
            if (node.has("code") && node.get("code").asInt() != 0) {
                String msg = node.path("errorMessage").asText(node.path("message").asText("部署失败"));
                throw new IllegalStateException("WeBASE-Front：" + msg);
            }
            for (String key : new String[]{"data", "contractAddress", "result"}) {
                if (node.has(key) && node.get(key).isTextual()) {
                    text = node.get(key).asText();
                    break;
                }
            }
        }
        text = text.replace("\"", "").trim();
        return text.matches("0x[0-9a-fA-F]{40}") ? text : null;
    }
}
