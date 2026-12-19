package com.ggbond.defectdetection.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import com.ggbond.defectdetection.chain.privatechain.model.bo.SimpleHashRegistryStoreHashInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.HalfShaftQualityRecordQualifiedShaftInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.service.HalfShaftQualityService;
import com.ggbond.defectdetection.chain.privatechain.service.SimpleHashRegistryService;
import com.ggbond.defectdetection.common.Result;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.fisco.bcos.sdk.model.TransactionReceipt;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 实时检测页「缺陷存证上链」接口（私有链）。
 *
 * <p>把「半轴编号 + 缺陷类别 + 缺陷图片」封装成一份存证内容：图片取 SHA-256，
 * 与编号、类别一起拼成固定字段顺序的文本，再对整段文本取 SHA-256 作为 bytes32
 * 调用私有链 SimpleHashRegistry.storeHash 上链，一笔交易即一个区块存证。</p>
 *
 * <p>采集原图（source=pending）无需人工复核；检出缺陷的图片（source=detected）
 * 必须先完成人工复核才允许上链。</p>
 */
@Slf4j
@RestController
@RequestMapping("/detectChain")
public class DetectChainController {

    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${detection.image.dir:./detectPicture/2}")
    private String imageDir;

    @Value("${chain.private-chain.contract.simple-hash-registry:}")
    private String contractAddress;

    @Autowired
    private PrivateChainClientProvider privateChain;

    @Autowired
    private SimpleHashRegistryService hashRegistryService;

    @Autowired
    private HalfShaftQualityService consortiumQualityService;

    /** 合格件的缺陷类别：只有这一类才同步到联盟链 */
    private static final String QUALIFIED_CATEGORY = "未检出缺陷";
    private static final String INSPECTOR = "AI 视觉检测";

    private final Map<String, Map<String, Object>> records = new ConcurrentHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();
    private final Object fileLock = new Object();

    @PostConstruct
    public void loadRecords() {
        Path file = storeFile();
        if (!Files.exists(file)) {
            return;
        }
        try {
            List<Map<String, Object>> list = mapper.readValue(file.toFile(),
                    new TypeReference<List<Map<String, Object>>>() {});
            for (Map<String, Object> record : list) {
                Object key = record.get("key");
                if (key != null) {
                    records.put(String.valueOf(key), new LinkedHashMap<>(record));
                }
            }
            boolean normalized = false;
            for (Map<String, Object> record : records.values()) {
                if (record.get("blockNumber") instanceof String) {
                    record.put("blockNumber", parseBlockNumber(record.get("blockNumber")));
                    normalized = true;
                }
            }
            if (normalized) {
                persist();
            }
            log.info("[detectChain] 已加载 {} 条存证记录", records.size());
        } catch (Exception e) {
            log.warn("[detectChain] 读取存证记录失败: {}", e.getMessage());
        }
    }

    /**
     * 存证总览：私有链区块高度 + 全部存证记录
     */
    @GetMapping("/overview")
    public Result overview() {
        Long height = privateChain.getBlockNumber();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("chainAvailable", height != null);
        data.put("blockNumber", height);
        data.put("contractAddress", contractAddress);
        List<Map<String, Object>> list = new ArrayList<>(records.values());
        list.sort(Comparator.comparing((Map<String, Object> r) -> String.valueOf(r.get("createdAt")))
                .thenComparing(r -> String.valueOf(r.get("key")))
                .reversed());
        data.put("records", list);
        return Result.success("获取成功", data);
    }

    /**
     * 登记一张待存证图片（幂等：同一 key 只生成一次半轴编号）
     */
    @PostMapping("/register")
    public synchronized Result register(@RequestBody Map<String, String> body) {
        String key = body == null ? null : body.get("key");
        if (key == null || key.isBlank()) {
            return Result.fail("缺少 key");
        }
        String imageName = cleanName(body.get("imageName"));
        if (imageName == null) {
            return Result.fail("缺少 imageName");
        }
        String source = "detected".equalsIgnoreCase(body.get("source")) ? "detected" : "pending";

        Map<String, Object> record = records.get(key);
        if (record == null) {
            record = new LinkedHashMap<>();
            record.put("key", key);
            record.put("workpieceNo", nextWorkpieceNo());
            record.put("reviewed", "pending".equals(source));
            record.put("reviewedTime", null);
            record.put("onChain", false);
            record.put("createdAt", LocalDateTime.now().format(TIME_FMT));
            records.put(key, record);
        }

        record.put("source", source);
        record.put("imageName", imageName);
        record.put("imageUrl", body.get("imageUrl"));
        if (!Boolean.TRUE.equals(record.get("onChain"))) {
            String category = body.get("defectCategory");
            if (category != null && !category.isBlank()) {
                record.put("defectCategory", category);
            }
        }
        persist();
        return Result.success("登记成功", record);
    }

    /**
     * 人工复核完成
     */
    @PostMapping("/review")
    public Result review(@RequestBody Map<String, String> body) {
        String key = body == null ? null : body.get("key");
        Map<String, Object> record = key == null ? null : records.get(key);
        if (record == null) {
            return Result.fail("记录不存在，请先登记");
        }
        record.put("reviewed", true);
        record.put("reviewedTime", LocalDateTime.now().format(TIME_FMT));
        persist();
        return Result.success("人工复核已完成", record);
    }

    /**
     * 上链存证：编号 + 类别 + 图片 封装后写入私有链
     */
    @PostMapping("/store")
    public synchronized Result store(@RequestBody Map<String, String> body) {
        String key = body == null ? null : body.get("key");
        Map<String, Object> record = key == null ? null : records.get(key);
        if (record == null) {
            return Result.fail("记录不存在，请先登记");
        }
        if (Boolean.TRUE.equals(record.get("onChain"))) {
            return Result.success("该记录已上链", record);
        }

        String source = String.valueOf(record.get("source"));
        boolean reviewed = Boolean.TRUE.equals(record.get("reviewed"));
        if ("detected".equals(source) && !reviewed) {
            return Result.fail("该缺陷件尚未完成人工复核，不能上链");
        }

        String imageName = cleanName(String.valueOf(record.get("imageName")));
        if (imageName == null) {
            return Result.fail("图片名无效");
        }
        Path dir = Paths.get(imageDir).toAbsolutePath().normalize();
        Path image = dir.resolve(imageName).normalize();
        if (!image.startsWith(dir) || !Files.exists(image)) {
            return Result.fail("图片文件不存在: " + imageName);
        }

        try {
            String imageSha = hex(sha256(Files.readAllBytes(image)));
            String packTime = LocalDateTime.now().format(TIME_FMT);
            String payload = "{"
                    + "\"workpieceNo\":\"" + esc(String.valueOf(record.get("workpieceNo"))) + "\","
                    + "\"defectCategory\":\"" + esc(String.valueOf(record.get("defectCategory"))) + "\","
                    + "\"imageName\":\"" + esc(imageName) + "\","
                    + "\"imageSha256\":\"0x" + imageSha + "\","
                    + "\"source\":\"" + source + "\","
                    + "\"reviewed\":" + reviewed + ","
                    + "\"packTime\":\"" + packTime + "\""
                    + "}";
            byte[] packHash = sha256(payload.getBytes(StandardCharsets.UTF_8));

            SimpleHashRegistryStoreHashInputBO input = new SimpleHashRegistryStoreHashInputBO();
            input.setFileHash(packHash);
            TransactionResponse response = hashRegistryService.storeHash(input);
            if (response.getReturnCode() != 0) {
                return Result.fail("上链失败: " + response.getReturnMessage());
            }
            TransactionReceipt receipt = response.getTransactionReceipt();

            record.put("onChain", true);
            record.put("fileHash", "0x" + hex(packHash));
            record.put("packPayload", payload);
            record.put("txHash", receipt.getTransactionHash());
            record.put("blockNumber", parseBlockNumber(receipt.getBlockNumber()));
            record.put("storeTime", packTime);
            syncToConsortium(record);
            persist();

            Map<String, Object> data = new LinkedHashMap<>(record);
            data.put("chainBlockNumber", privateChain.getBlockNumber());
            log.info("[detectChain] 上链成功 {} 区块 {}", record.get("workpieceNo"), receipt.getBlockNumber());
            return Result.success("上链成功", data);
        } catch (Exception e) {
            log.error("[detectChain] 上链异常: {}", e.getMessage(), e);
            return Result.fail("上链异常: " + e.getMessage());
        }
    }

    /**
     * 手动补发联盟链同步（私有链已上链的合格件）
     */
    @PostMapping("/syncConsortium")
    public synchronized Result syncConsortium(@RequestBody Map<String, String> body) {
        String key = body == null ? null : body.get("key");
        Map<String, Object> record = key == null ? null : records.get(key);
        if (record == null) {
            return Result.fail("记录不存在，请先登记");
        }
        if (!Boolean.TRUE.equals(record.get("onChain"))) {
            return Result.fail("该记录尚未上私有链，不能同步联盟链");
        }
        if (!isQualified(record)) {
            return Result.fail("只有合格件才同步联盟链");
        }
        if (Boolean.TRUE.equals(record.get("consortiumSynced"))) {
            return Result.success("该记录已同步联盟链", record);
        }
        syncToConsortium(record);
        persist();
        if (Boolean.TRUE.equals(record.get("consortiumSynced"))) {
            return Result.success("联盟链同步成功", record);
        }
        return Result.fail("联盟链同步失败: " + record.get("consortiumError"));
    }

    /**
     * 合格件 = 来源为采集/检测通过且缺陷类别为「未检出缺陷」
     */
    private boolean isQualified(Map<String, Object> record) {
        return "pending".equals(String.valueOf(record.get("source")))
                && QUALIFIED_CATEGORY.equals(String.valueOf(record.get("defectCategory")));
    }

    /**
     * 把合格件的编号 + 质检信息同步到联盟链，并带上私有链存证溯源信息
     */
    private void syncToConsortium(Map<String, Object> record) {
        record.put("consortiumSynced", false);
        record.put("consortiumError", null);
        if (!isQualified(record)) {
            return;
        }
        String address = consortiumQualityService.getAddress();
        if (address == null || address.isBlank()) {
            record.put("consortiumError", "联盟链合约未配置");
            return;
        }
        try {
            String imageSha = "";
            Object payloadText = record.get("packPayload");
            if (payloadText != null) {
                Map<String, Object> payload = mapper.readValue(String.valueOf(payloadText),
                        new TypeReference<Map<String, Object>>() {});
                Object sha = payload.get("imageSha256");
                imageSha = sha == null ? "" : String.valueOf(sha);
            }

            HalfShaftQualityRecordQualifiedShaftInputBO input = new HalfShaftQualityRecordQualifiedShaftInputBO();
            input.setSn(String.valueOf(record.get("workpieceNo")));
            input.setQualityResult("合格");
            input.setDefectCount(BigInteger.ZERO);
            input.setInspectionTime(String.valueOf(record.get("createdAt")));
            input.setInspector(INSPECTOR);
            input.setImageName(String.valueOf(record.get("imageName")));
            input.setImageSha256(imageSha);
            input.setPrivateChainHash(hexToBytes(String.valueOf(record.get("fileHash"))));
            input.setPrivateTxHash(String.valueOf(record.get("txHash")));
            input.setPrivateBlockNumber(BigInteger.valueOf(parseBlockNumber(record.get("blockNumber"))));

            TransactionResponse response = consortiumQualityService.recordQualifiedShaft(input);
            if (response.getReturnCode() != 0) {
                record.put("consortiumError", response.getReturnMessage());
                return;
            }
            TransactionReceipt receipt = response.getTransactionReceipt();
            record.put("consortiumSynced", true);
            record.put("consortiumTxHash", receipt.getTransactionHash());
            record.put("consortiumBlockNumber", parseBlockNumber(receipt.getBlockNumber()));
            record.put("consortiumSyncTime", LocalDateTime.now().format(TIME_FMT));
            log.info("[detectChain] 联盟链同步成功 {} 区块 {}", record.get("workpieceNo"), record.get("consortiumBlockNumber"));
        } catch (Exception e) {
            record.put("consortiumError", e.getMessage());
            log.warn("[detectChain] 联盟链同步失败 {}: {}", record.get("workpieceNo"), e.getMessage());
        }
    }

    private static byte[] hexToBytes(String hex) {
        String text = hex.startsWith("0x") || hex.startsWith("0X") ? hex.substring(2) : hex;
        byte[] out = new byte[text.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private String nextWorkpieceNo() {
        String prefix = "SN-" + LocalDateTime.now().format(NO_DATE) + "-";
        int max = 0;
        for (Map<String, Object> record : records.values()) {
            String no = String.valueOf(record.get("workpieceNo"));
            if (no.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(no.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // 历史记录编号不是纯序号，跳过
                }
            }
        }
        return String.format("%s%03d", prefix, max + 1);
    }

    private void persist() {
        synchronized (fileLock) {
            try {
                Path file = storeFile();
                Files.createDirectories(file.getParent());
                mapper.writerWithDefaultPrettyPrinter()
                        .writeValue(file.toFile(), new ArrayList<>(records.values()));
            } catch (Exception e) {
                log.warn("[detectChain] 写入存证记录失败: {}", e.getMessage());
            }
        }
    }

    private Path storeFile() {
        return Paths.get("./data/detect-chain-records.json").toAbsolutePath().normalize();
    }

    private String cleanName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String clean = new File(name.trim()).getName();
        return clean.isBlank() ? null : clean;
    }

    private static long parseBlockNumber(Object value) {
        if (value == null) {
            return 0L;
        }
        String text = String.valueOf(value).trim();
        if (text.startsWith("0x") || text.startsWith("0X")) {
            return new BigInteger(text.substring(2), 16).longValue();
        }
        return new BigInteger(text).longValue();
    }

    private static byte[] sha256(byte[] data) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(data);
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static String esc(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
