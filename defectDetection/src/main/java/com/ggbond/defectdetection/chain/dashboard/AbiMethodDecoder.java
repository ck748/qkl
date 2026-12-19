package com.ggbond.defectdetection.chain.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bouncycastle.crypto.digests.KeccakDigest;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 交易 input 解码器：按合约 ABI 匹配 4 字节函数选择子并解码参数。
 *
 * <p>仅覆盖本项目合约用到的类型（uint、int、address、bool、bytesN、string、bytes），
 * 数组与元组等复杂类型不做展开，值以占位串返回，保证大屏展示不因个别类型失败而整体报错。</p>
 */
public class AbiMethodDecoder {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final BigInteger TWO_256 = BigInteger.ONE.shiftLeft(256);

    /** 单个 ABI 函数定义 */
    private static class Method {
        final String contract;
        final String name;
        final List<String> paramNames = new ArrayList<>();
        final List<String> paramTypes = new ArrayList<>();

        Method(String contract, String name) {
            this.contract = contract;
            this.name = name;
        }
    }

    /** 解码结果：合约名、方法名与逐参数明细 */
    public static class Decoded {
        public final String contract;
        public final String method;
        public final List<Map<String, Object>> params;

        Decoded(String contract, String method, List<Map<String, Object>> params) {
            this.contract = contract;
            this.method = method;
            this.params = params;
        }
    }

    private final Map<String, Method> bySelector = new HashMap<>();

    /**
     * 载入一份合约 ABI
     *
     * @param contractName 合约名（用于展示）
     * @param abiJson      ABI 文本
     */
    public void addAbi(String contractName, String abiJson) {
        if (abiJson == null || abiJson.trim().isEmpty()) {
            return;
        }
        try {
            JsonNode root = MAPPER.readTree(abiJson);
            if (!root.isArray()) {
                return;
            }
            for (JsonNode entry : root) {
                if (!"function".equals(entry.path("type").asText())) {
                    continue;
                }
                String name = entry.path("name").asText();
                JsonNode inputs = entry.path("inputs");
                Method m = new Method(contractName, name);
                StringBuilder sig = new StringBuilder(name).append('(');
                for (int i = 0; i < inputs.size(); i++) {
                    JsonNode in = inputs.get(i);
                    String type = canonicalType(in);
                    m.paramNames.add(in.path("name").asText("arg" + i));
                    m.paramTypes.add(type);
                    if (i > 0) {
                        sig.append(',');
                    }
                    sig.append(type);
                }
                sig.append(')');
                bySelector.put(selectorOf(sig.toString()), m);
            }
        } catch (Exception e) {
            // ABI 解析失败不影响其他合约
        }
    }

    public boolean isEmpty() {
        return bySelector.isEmpty();
    }

    /**
     * 解码交易 input（0x + 4 字节选择子 + ABI 编码参数）
     *
     * @return 未匹配到已知方法时返回 null
     */
    public Decoded decode(String inputHex) {
        if (inputHex == null) {
            return null;
        }
        String s = inputHex.startsWith("0x") ? inputHex.substring(2) : inputHex;
        if (s.length() < 8) {
            return null;
        }
        Method m = bySelector.get(s.substring(0, 8).toLowerCase());
        if (m == null) {
            return null;
        }
        String body = s.substring(8);
        List<String> words = new ArrayList<>();
        for (int i = 0; i + 64 <= body.length(); i += 64) {
            words.add(body.substring(i, i + 64));
        }
        List<Map<String, Object>> params = new ArrayList<>();
        for (int i = 0; i < m.paramTypes.size(); i++) {
            String type = m.paramTypes.get(i);
            String value;
            try {
                if (isDynamic(type)) {
                    if (i >= words.size()) {
                        value = "";
                    } else {
                        int offset = wordInt(words.get(i)).intValue();
                        value = decodeAt(type, words, offset / 32);
                    }
                } else {
                    value = i < words.size() ? decodeStatic(type, words.get(i)) : "";
                }
            } catch (Exception e) {
                value = "(解码失败)";
            }
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("name", m.paramNames.get(i));
            p.put("type", type);
            p.put("value", value);
            params.add(p);
        }
        return new Decoded(m.contract, m.name, params);
    }

    // ---------- 内部工具 ----------

    private String decodeAt(String type, List<String> words, int pos) {
        if (pos < 0 || pos >= words.size()) {
            return "";
        }
        if ("string".equals(type) || "bytes".equals(type)) {
            int len = wordInt(words.get(pos)).intValue();
            int nWords = (len + 31) / 32;
            byte[] raw = new byte[Math.min(len, nWords * 32)];
            for (int i = 0; i < nWords && pos + 1 + i < words.size(); i++) {
                byte[] word = hexToBytes(words.get(pos + 1 + i));
                int from = i * 32;
                int copy = Math.min(32, raw.length - from);
                if (copy <= 0) {
                    break;
                }
                System.arraycopy(word, 0, raw, from, copy);
            }
            return "string".equals(type) ? new String(raw, StandardCharsets.UTF_8) : "0x" + bytesToHex(raw);
        }
        // 复杂类型（数组/元组）不展开
        return "(复杂类型)";
    }

    private String decodeStatic(String type, String word) {
        if (type.startsWith("uint")) {
            return wordInt(word).toString();
        }
        if (type.startsWith("int")) {
            BigInteger v = wordInt(word);
            if (v.bitLength() == 256) {
                v = v.subtract(TWO_256);
            }
            return v.toString();
        }
        if ("address".equals(type)) {
            return "0x" + word.substring(24);
        }
        if ("bool".equals(type)) {
            return wordInt(word).signum() != 0 ? "true" : "false";
        }
        if (type.startsWith("bytes")) {
            int n = Integer.parseInt(type.substring(5));
            return "0x" + word.substring(0, Math.min(64, n * 8));
        }
        return "(复杂类型)";
    }

    private boolean isDynamic(String type) {
        return "string".equals(type) || "bytes".equals(type)
                || type.endsWith("]") || type.startsWith("tuple");
    }

    private String canonicalType(JsonNode in) {
        String type = in.path("type").asText();
        if (type.startsWith("tuple")) {
            StringBuilder sb = new StringBuilder("(");
            JsonNode comps = in.path("components");
            for (int i = 0; i < comps.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(canonicalType(comps.get(i)));
            }
            sb.append(')');
            // 保留 tuple 的数组后缀，如 tuple[2]
            String suffix = type.substring("tuple".length());
            return sb.toString() + suffix;
        }
        return type;
    }

    private String selectorOf(String signature) {
        KeccakDigest digest = new KeccakDigest(256);
        byte[] in = signature.getBytes(StandardCharsets.UTF_8);
        digest.update(in, 0, in.length);
        byte[] out = new byte[32];
        digest.doFinal(out, 0);
        return bytesToHex(out).substring(0, 8);
    }

    private BigInteger wordInt(String word) {
        return new BigInteger(word, 16);
    }

    private byte[] hexToBytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
