package com.ggbond.defectdetection.service.blockchain;

import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import lombok.extern.slf4j.Slf4j;
import org.fisco.bcos.sdk.client.protocol.response.BcosBlock;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.ggbond.defectdetection.service.AIAnalysisService;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 产品溯源区块链服务（私有链合约）
 * 使用私有链的车间合约查询数据
 */
@Service
@Slf4j
public class NewProductTraceService {
    
    @Value("${chain.private-chain.enabled:false}")
    private boolean blockchainEnabled;
    
    // 原材料合约地址
    @Value("${chain.private-chain.contract.raw-material:}")
    private String rawMaterialAddress;
    
    // 车间合约地址
    @Value("${chain.private-chain.contract.workshop-one:}")
    private String workshop1Address;
    
    @Value("${chain.private-chain.contract.workshop-two:}")
    private String workshop2Address;
    
    @Value("${chain.private-chain.contract.workshop-three:}")
    private String workshop3Address;
    
    @Value("${chain.private-chain.contract.workshop-four:}")
    private String workshop4Address;
    
    @Value("${ai.local.model:qwen2.5:7b}")
    private String aiModel;
    
    @Autowired
    private PrivateChainClientProvider privateChain;
    
    // 交易处理器（懒获取，节点不可达时不阻塞启动）
    private AssembleTransactionProcessor txProcessor;
    
    // ABI内容
    private String rawMaterialAbi;
    private String workshop1Abi;
    private String workshop2Abi;
    private String workshop3Abi;
    private String workshop4Abi;
    
    @Autowired(required = false)
    private AIAnalysisService aiAnalysisService;
    
    @PostConstruct
    public void init() {
        if (!blockchainEnabled) {
            log.info("区块链功能未启用");
            return;
        }
        
        try {
            log.info("开始初始化产品溯源服务（私有链）...");
            
            if (privateChain == null) {
                log.warn("私有链 Provider 未注入");
                blockchainEnabled = false;
                return;
            }
            
            // 加载ABI
            rawMaterialAbi = loadAbi("chain/private-chain/abi/RawMaterial.abi", "原料合约");
            workshop1Abi = loadAbi("chain/private-chain/abi/WorkshopOne.abi", "车间1");
            workshop2Abi = loadAbi("chain/private-chain/abi/WorkshopTwo.abi", "车间2");
            workshop3Abi = loadAbi("chain/private-chain/abi/WorkshopThree.abi", "车间3");
            workshop4Abi = loadAbi("chain/private-chain/abi/WorkshopFour.abi", "车间4");
            
            log.info("✅ 产品溯源服务初始化成功!");
            log.info("车间合约地址: W1={}, W2={}, W3={}, W4={}", 
                     workshop1Address, workshop2Address, workshop3Address, workshop4Address);
            
        } catch (Exception e) {
            log.error("初始化产品溯源服务失败: {}", e.getMessage(), e);
            blockchainEnabled = false;
        }
    }
    
    /**
     * 懒获取交易处理器，节点不可达时抛业务异常
     */
    private AssembleTransactionProcessor txProcessor() {
        if (!blockchainEnabled) {
            throw new IllegalStateException("私有链未启用");
        }
        AssembleTransactionProcessor processor = privateChain.getTxProcessor();
        if (processor == null) {
            throw new IllegalStateException("私有链节点不可达: " + privateChain.getPeers());
        }
        return processor;
    }
    
    /**
     * 调用合约的 from 地址
     */
    private String fromAddress() {
        return privateChain.getClient().getCryptoSuite().getCryptoKeyPair().getAddress();
    }
    
    private String loadAbi(String abiPath, String contractName) {
        try {
            InputStream is = getClass().getClassLoader().getResourceAsStream(abiPath);
            if (is == null) {
                log.warn("{}合约ABI文件不存在: {}", contractName, abiPath);
                return null;
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("加载{}合约ABI失败: {}", contractName, e.getMessage());
            return null;
        }
    }
    
    /**
     * 单次合约调用，失败返回null，不影响同车间其他工序
     */
    private List<Object> tryCall(String address, String abi, String function, List<Object> args) {
        if (abi == null || address == null || address.isEmpty()) {
            return null;
        }
        try {
            CallResponse resp = txProcessor().sendCall(fromAddress(), address, abi, function, args);
            if ("Success".equals(resp.getReturnMessage()) && resp.getReturnObject() != null) {
                return resp.getReturnObject();
            }
            log.warn("调用{}失败: {}", function, resp.getReturnMessage());
        } catch (Exception e) {
            log.warn("调用{}异常: {}", function, e.getMessage());
        }
        return null;
    }
    
    private static String s(Object o) {
        return o == null ? "" : o.toString();
    }
    
    private static boolean notBlank(Object o) {
        return o != null && !o.toString().trim().isEmpty();
    }
    
    private static long num(Object o) {
        try {
            return new BigInteger(o.toString()).longValue();
        } catch (Exception e) {
            return -1;
        }
    }
    
    private static final Pattern NUMBER_PATTERN = Pattern.compile("-?\\d+(\\.\\d+)?");
    
    /** 从"1150℃"、"0.25mm/r"这类字符串提取第一个数值，取不到返回NaN */
    private static double parseNum(Object o) {
        if (o == null) return Double.NaN;
        Matcher m = NUMBER_PATTERN.matcher(o.toString());
        if (m.find()) {
            try {
                return Double.parseDouble(m.group());
            } catch (NumberFormatException ignored) {
            }
        }
        return Double.NaN;
    }
    
    private static boolean inRange(Object value, double min, double max) {
        double v = parseNum(value);
        return !Double.isNaN(v) && v >= min && v <= max;
    }
    
    /** FISCO 时间戳单位不确定，做秒/毫秒自适应 */
    private static String formatTs(long ts) {
        if (ts > 1_000_000_000_000L) ts /= 1000;
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(ts * 1000));
    }
    
    @SuppressWarnings("unchecked")
    private static Map<String, Object> getMap(Map<String, Object> root, String... path) {
        Object cur = root;
        for (String key : path) {
            if (!(cur instanceof Map)) return null;
            cur = ((Map<String, Object>) cur).get(key);
        }
        return cur instanceof Map ? (Map<String, Object>) cur : null;
    }
    
    /**
     * 查询产品完整溯源信息
     */
    public Map<String, Object> queryProductTrace(String productId) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            log.info("🔍 查询产品溯源信息: {}", productId);
            
            if (productId == null || productId.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "产品ID不能为空");
                return result;
            }
            
            if (!blockchainEnabled) {
                log.error("区块链未启用");
                result.put("success", false);
                result.put("message", "区块链服务未启用");
                return result;
            }
            
            Map<String, Object> productData = new HashMap<>();
            productData.put("productId", productId);
            
            // 先查车间1：cutting.materialBatch 存的是原料型号键（RawMaterial._snToBatch 按型号索引）
            Map<String, Object> workshop1Data = queryWorkshop1Data(productId);
            if (workshop1Data != null) {
                productData.put("workshop1", workshop1Data);
                Map<String, Object> cutting = getMap(workshop1Data, "cutting");
                if (cutting != null && notBlank(cutting.get("materialBatch"))) {
                    productData.put("materialBatch", cutting.get("materialBatch"));
                }
            }
            
            // 查询原料产地数据（单件码查不到时回退用型号键）
            String modelKey = s(productData.get("materialBatch"));
            Map<String, Object> rawMaterialData = queryRawMaterialData(productId, modelKey);
            if (rawMaterialData != null) {
                productData.put("rawMaterial", rawMaterialData);
                if (notBlank(rawMaterialData.get("productModel"))) {
                    productData.put("productModel", rawMaterialData.get("productModel"));
                }
            }
            
            Map<String, Object> workshop2Data = queryWorkshop2Data(productId);
            if (workshop2Data != null) {
                productData.put("workshop2", workshop2Data);
                Map<String, Object> gear = getMap(workshop2Data, "gear");
                if (gear != null && gear.containsKey("gearAccuracy")) {
                    productData.put("gearAccuracy", gear.get("gearAccuracy"));
                }
            }
            
            Map<String, Object> workshop3Data = queryWorkshop3Data(productId);
            if (workshop3Data != null) {
                productData.put("workshop3", workshop3Data);
                Map<String, Object> inspection = getMap(workshop3Data, "inspection");
                if (inspection != null && inspection.containsKey("defectLevel")) {
                    productData.put("defectLevel", inspection.get("defectLevel"));
                }
            }
            
            Map<String, Object> workshop4Data = queryWorkshop4Data(productId);
            if (workshop4Data != null) {
                productData.put("workshop4", workshop4Data);
                Map<String, Object> painting = getMap(workshop4Data, "painting");
                if (painting != null && painting.containsKey("paintThickness")) {
                    productData.put("paintThickness", painting.get("paintThickness"));
                }
                Map<String, Object> packing = getMap(workshop4Data, "packing");
                if (packing != null && notBlank(packing.get("packTime"))) {
                    productData.put("factoryDate", packing.get("packTime"));
                }
            }
            
            productData.put("qualityStatus", computeQualityStatus(productData));
            
            Map<String, Object> blockchainInfo = buildBlockchainInfo();
            if (blockchainInfo != null) {
                productData.put("blockchainInfo", blockchainInfo);
                productData.put("isOnChain", true);
            } else {
                productData.put("isOnChain", false);
            }
            
            result.put("success", true);
            result.put("message", "查询成功");
            result.put("data", productData);
            
            log.info("✅ 产品溯源信息查询成功: {}", productId);
            
        } catch (Exception e) {
            log.error("查询产品溯源信息失败: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "查询失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 查询原料产地数据。
     * RawMaterial._snToBatch 的键是型号（如 SN-1）而非单件码，
     * 因此先用单件码尝试，失败后用车间1切割记录里的 materialBatch 再查，
     * 最后用 getBatchInfo 补齐型号与链上入库时间。
     */
    private Map<String, Object> queryRawMaterialData(String productId, String modelKey) {
        List<Object> a = tryCall(rawMaterialAddress, rawMaterialAbi, "getBatchInfoBySN", Arrays.asList(productId));
        if ((a == null || a.size() < 7) && notBlank(modelKey)) {
            a = tryCall(rawMaterialAddress, rawMaterialAbi, "getBatchInfoBySN", Arrays.asList(modelKey));
        }
        // 回退：_snToBatch 未写入（合约重部署或旧批次）时，枚举批次按 花键批次/型号 匹配
        if ((a == null || a.size() < 7) && notBlank(modelKey)) {
            List<Object> c = tryCall(rawMaterialAddress, rawMaterialAbi, "getBatchCount", Collections.emptyList());
            long count = (c == null || c.isEmpty()) ? 0 : Math.min(num(c.get(0)), 50);
            for (int i = 0; i < count; i++) {
                List<Object> g = tryCall(rawMaterialAddress, rawMaterialAbi, "getBatchByIndex", Arrays.asList((Object) i));
                if (g == null || g.size() < 7) continue;
                if (modelKey.equals(s(g.get(2))) || modelKey.equals(s(g.get(3)))) {
                    // 对齐 getBatchInfoBySN 布局: batchId, manufacturer, shaftBatch, total, destination, used, remaining
                    a = Arrays.asList(g.get(0), g.get(1), g.get(2), g.get(4), "", g.get(5), g.get(6));
                    break;
                }
            }
        }
        if (a == null || a.size() < 7) {
            return null;
        }
        
        Map<String, Object> rawMaterial = new HashMap<>();
        rawMaterial.put("batchNo", s(a.get(0)));       // batchId
        rawMaterial.put("supplier", s(a.get(1)));      // manufacturer
        rawMaterial.put("materialType", s(a.get(2)));  // shaftBatch
        rawMaterial.put("totalQuantity", num(a.get(3)));
        rawMaterial.put("origin", s(a.get(4)));        // destination
        rawMaterial.put("usedQuantity", num(a.get(5)));
        rawMaterial.put("remainingQuantity", num(a.get(6)));
        
        // getBatchInfo 补齐 目的地/型号(b[2])/链上创建时间(b[7])
        List<Object> b = tryCall(rawMaterialAddress, rawMaterialAbi, "getBatchInfo", Arrays.asList(s(a.get(0))));
        if (b != null && b.size() >= 8) {
            if (!notBlank(rawMaterial.get("origin"))) {
                rawMaterial.put("origin", s(b.get(4)));
            }
            rawMaterial.put("productModel", s(b.get(2)));
            long ts = num(b.get(7));
            if (ts > 0) {
                rawMaterial.put("createDate", formatTs(ts));
            }
        }
        
        return rawMaterial;
    }
    
    /**
     * 查询车间1数据（切割、压花键、锻造）
     */
    private Map<String, Object> queryWorkshop1Data(String productId) {
        Map<String, Object> workshop1 = new HashMap<>();
        
        List<Object> data = tryCall(workshop1Address, workshop1Abi, "getFullCuttingData", Arrays.asList(productId));
        if (data != null && data.size() >= 5 && Boolean.TRUE.equals(data.get(4))) {
            Map<String, String> cutting = new HashMap<>();
            cutting.put("materialBatch", s(data.get(0)));
            cutting.put("cutSize", s(data.get(1)));
            cutting.put("cutSpeed", s(data.get(2)));
            cutting.put("operator", s(data.get(3)));
            workshop1.put("cutting", cutting);
        }
        
        // getPressingData 无 exists 标志，全空串视为无记录
        data = tryCall(workshop1Address, workshop1Abi, "getPressingData", Arrays.asList(productId));
        if (data != null && data.size() >= 3
                && (notBlank(data.get(0)) || notBlank(data.get(1)) || notBlank(data.get(2)))) {
            Map<String, String> pressing = new HashMap<>();
            pressing.put("pressure", s(data.get(0)));
            pressing.put("splineSize", s(data.get(1)));
            pressing.put("equipmentNo", s(data.get(2)));
            workshop1.put("pressing", pressing);
        }
        
        data = tryCall(workshop1Address, workshop1Abi, "getFullForgingData", Arrays.asList(productId));
        if (data != null && data.size() >= 5 && Boolean.TRUE.equals(data.get(4))) {
            Map<String, String> forging = new HashMap<>();
            forging.put("forgingTemp", s(data.get(0)));
            forging.put("pressure", s(data.get(1)));
            forging.put("holdTime", s(data.get(2)));
            forging.put("defect", s(data.get(3)));
            workshop1.put("forging", forging);
        }
        
        return workshop1.isEmpty() ? null : workshop1;
    }
    
    /**
     * 查询车间2数据（钻孔、热处理、粗车盘、加工齿）
     */
    private Map<String, Object> queryWorkshop2Data(String productId) {
        Map<String, Object> workshop2 = new HashMap<>();
        
        List<Object> data = tryCall(workshop2Address, workshop2Abi, "getFullDrillingData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> drilling = new HashMap<>();
            drilling.put("holeSize", s(data.get(0)));
            drilling.put("holeDepth", s(data.get(1)));
            drilling.put("equipmentSpeed", s(data.get(2)));
            workshop2.put("drilling", drilling);
        }
        
        data = tryCall(workshop2Address, workshop2Abi, "getFullHeatTreatmentData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> heat = new HashMap<>();
            heat.put("heatingTemp", s(data.get(0)));
            heat.put("holdTime", s(data.get(1)));
            heat.put("coolingRate", s(data.get(2)));
            workshop2.put("heatTreatment", heat);
        }
        
        data = tryCall(workshop2Address, workshop2Abi, "getFullTurningData", Arrays.asList(productId));
        if (data != null && data.size() >= 5 && Boolean.TRUE.equals(data.get(4))) {
            Map<String, String> turning = new HashMap<>();
            turning.put("rotationSpeed", s(data.get(0)));
            turning.put("feedRate", s(data.get(1)));
            turning.put("tolerance", s(data.get(2)));
            turning.put("toolType", s(data.get(3)));
            workshop2.put("turning", turning);
        }
        
        data = tryCall(workshop2Address, workshop2Abi, "getFullGearProcessingData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> gear = new HashMap<>();
            gear.put("gearAccuracy", s(data.get(0)));
            gear.put("surfaceHardness", s(data.get(1)));
            gear.put("equipmentNo", s(data.get(2)));
            workshop2.put("gear", gear);
        }
        
        return workshop2.isEmpty() ? null : workshop2;
    }
    
    /**
     * 查询车间3数据（淬火、校直、检验、精车孔）
     */
    private Map<String, Object> queryWorkshop3Data(String productId) {
        Map<String, Object> workshop3 = new HashMap<>();
        
        List<Object> data = tryCall(workshop3Address, workshop3Abi, "getFullQuenchingData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> quenching = new HashMap<>();
            quenching.put("quenchingTemp", s(data.get(0)));
            quenching.put("coolingMedium", s(data.get(1)));
            quenching.put("hardness", s(data.get(2)));
            workshop3.put("quenching", quenching);
        }
        
        data = tryCall(workshop3Address, workshop3Abi, "getFullStraighteningData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> straightening = new HashMap<>();
            straightening.put("straighteningForce", s(data.get(0)));
            straightening.put("temperingTemp", s(data.get(1)));
            straightening.put("holdTime", s(data.get(2)));
            workshop3.put("straightening", straightening);
        }
        
        data = tryCall(workshop3Address, workshop3Abi, "getFullInspectionData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> inspection = new HashMap<>();
            inspection.put("defectLevel", s(data.get(0)));
            inspection.put("defectPosition", s(data.get(1)));
            inspection.put("inspector", s(data.get(2)));
            workshop3.put("inspection", inspection);
        }
        
        data = tryCall(workshop3Address, workshop3Abi, "getFullFineTurningData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> fineTurning = new HashMap<>();
            fineTurning.put("tolerance", s(data.get(0)));
            fineTurning.put("holeAccuracy", s(data.get(1)));
            fineTurning.put("equipmentNo", s(data.get(2)));
            workshop3.put("fineTurning", fineTurning);
        }
        
        return workshop3.isEmpty() ? null : workshop3;
    }
    
    /**
     * 查询车间4数据（喷漆、包装、终检）
     */
    private Map<String, Object> queryWorkshop4Data(String productId) {
        Map<String, Object> workshop4 = new HashMap<>();
        
        List<Object> data = tryCall(workshop4Address, workshop4Abi, "getFullPaintingData", Arrays.asList(productId));
        if (data != null && data.size() >= 4 && Boolean.TRUE.equals(data.get(3))) {
            Map<String, String> painting = new HashMap<>();
            painting.put("paintThickness", s(data.get(0)));
            painting.put("sprayPressure", s(data.get(1)));
            painting.put("paintBatch", s(data.get(2)));
            workshop4.put("painting", painting);
        }
        
        data = tryCall(workshop4Address, workshop4Abi, "getFullPackingData", Arrays.asList(productId));
        if (data != null && data.size() >= 3 && Boolean.TRUE.equals(data.get(2))) {
            Map<String, String> packing = new HashMap<>();
            packing.put("packTime", s(data.get(0)));
            packing.put("packOperator", s(data.get(1)));
            workshop4.put("packing", packing);
        }
        
        data = tryCall(workshop4Address, workshop4Abi, "getQualityInspectionData", Arrays.asList(productId));
        if (data != null && data.size() >= 6 && Boolean.TRUE.equals(data.get(5))) {
            Map<String, Object> quality = new HashMap<>();
            quality.put("qualifiedCount", num(data.get(0)));
            quality.put("scratchCount", num(data.get(1)));
            quality.put("crackCount", num(data.get(2)));
            quality.put("inspectionTime", s(data.get(3)));
            quality.put("inspector", s(data.get(4)));
            workshop4.put("quality", quality);
        }
        
        return workshop4.isEmpty() ? null : workshop4;
    }
    
    /**
     * 基于链上真实数据判定质量状态
     */
    private String computeQualityStatus(Map<String, Object> productData) {
        Map<String, Object> quality = getMap(productData, "workshop4", "quality");
        Map<String, Object> inspection = getMap(productData, "workshop3", "inspection");
        Map<String, Object> forging = getMap(productData, "workshop1", "forging");
        
        if (quality != null) {
            if (num(quality.get("crackCount")) > 0) return "不合格";
        }
        if (inspection != null) {
            String defectLevel = s(inspection.get("defectLevel"));
            if (defectLevel.contains("裂纹") || defectLevel.contains("严重") || defectLevel.contains("断裂")) return "不合格";
        }
        if (forging != null) {
            String defect = s(forging.get("defect"));
            if (defect.contains("裂纹") || defect.contains("断裂") || defect.contains("严重")) return "不合格";
        }
        if (quality != null && num(quality.get("scratchCount")) > 0) return "待复检";
        if (inspection != null) {
            String defectLevel = s(inspection.get("defectLevel"));
            if (notBlank(defectLevel) && !"无".equals(defectLevel)) return "待复检";
        }
        if (getMap(productData, "workshop4", "packing") != null) return "合格";
        return "待检测";
    }
    
    /**
     * 区块链存证信息（只放真实链上值）
     */
    private Map<String, Object> buildBlockchainInfo() {
        try {
            BigInteger blockNumber = privateChain.getClient().getBlockNumber().getBlockNumber();
            BcosBlock block = privateChain.getClient().getBlockByNumber(blockNumber, false);
            
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("blockNumber", blockNumber.toString());
            if (block != null && block.getBlock() != null) {
                info.put("blockHash", s(block.getBlock().getHash()));
                long ts = num(block.getBlock().getTimestamp());
                if (ts > 0) {
                    info.put("blockTime", formatTs(ts));
                }
            }
            info.put("network", "FISCO BCOS 私有链");
            info.put("peers", privateChain.getPeers());
            info.put("fromAddress", fromAddress());
            Map<String, String> contracts = new LinkedHashMap<>();
            contracts.put("rawMaterial", rawMaterialAddress);
            contracts.put("workshop1", workshop1Address);
            contracts.put("workshop2", workshop2Address);
            contracts.put("workshop3", workshop3Address);
            contracts.put("workshop4", workshop4Address);
            info.put("contracts", contracts);
            return info;
        } catch (Exception e) {
            log.warn("构建区块链存证信息失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * AI智能认证：规则引擎打分（确定性、可解释） + LLM 生成总结文案（带超时兜底）
     */
    public Map<String, Object> analyzeWorkshopData(Map<String, Object> productData) {
        Map<String, Object> result = ruleCertify(productData);
        result.put("success", true);
        result.put("modelVersion", "规则引擎 v1.0");
        
        String llmSummary = null;
        if (aiAnalysisService != null) {
            try {
                llmSummary = CompletableFuture
                        .supplyAsync(() -> aiAnalysisService.analyzeWithPrompt(buildWorkshopAnalysisPrompt(productData)))
                        .get(30, TimeUnit.SECONDS);
                result.put("useFallback", false);
                result.put("modelVersion", "规则引擎 v1.0 + Ollama " + aiModel);
            } catch (Exception e) {
                log.warn("AI文案生成降级: {}", e.getMessage());
                result.put("useFallback", true);
            }
        } else {
            log.info("AI分析服务未启用，使用规则引擎结论");
            result.put("useFallback", true);
        }
        
        if (llmSummary != null && !llmSummary.trim().isEmpty()) {
            result.put("overallAssessment", llmSummary.trim());
            result.put("rawAnalysis", llmSummary);
        } else {
            result.put("overallAssessment", buildRuleSummary(result));
        }
        
        return result;
    }
    
    /**
     * 规则认证：14个检查项，标准与链上合约 _check*Quality 规则一致
     */
    private Map<String, Object> ruleCertify(Map<String, Object> productData) {
        List<Map<String, Object>> details = new ArrayList<>();
        
        Map<String, Object> cutting = getMap(productData, "workshop1", "cutting");
        Map<String, Object> pressing = getMap(productData, "workshop1", "pressing");
        Map<String, Object> forging = getMap(productData, "workshop1", "forging");
        Map<String, Object> drilling = getMap(productData, "workshop2", "drilling");
        Map<String, Object> heat = getMap(productData, "workshop2", "heatTreatment");
        Map<String, Object> turning = getMap(productData, "workshop2", "turning");
        Map<String, Object> gear = getMap(productData, "workshop2", "gear");
        Map<String, Object> quenching = getMap(productData, "workshop3", "quenching");
        Map<String, Object> straightening = getMap(productData, "workshop3", "straightening");
        Map<String, Object> inspection = getMap(productData, "workshop3", "inspection");
        Map<String, Object> fineTurning = getMap(productData, "workshop3", "fineTurning");
        Map<String, Object> painting = getMap(productData, "workshop4", "painting");
        Map<String, Object> packing = getMap(productData, "workshop4", "packing");
        Map<String, Object> quality = getMap(productData, "workshop4", "quality");
        
        addCheck(details, "切割下料", "workshop1", cutting != null,
                cutting != null && inRange(cutting.get("cutSpeed"), 100, 150)
                        && (s(cutting.get("cutSize")).contains("mm") || s(cutting.get("cutSize")).length() == 15),
                cutting != null ? "速度 " + s(cutting.get("cutSpeed")) + "，尺寸 " + s(cutting.get("cutSize")) : "",
                "切割速度100-150 RPM，尺寸含mm", false);
        
        addCheck(details, "压花键", "workshop1", pressing != null,
                pressing != null && inRange(pressing.get("pressure"), 200, 300),
                pressing != null ? "压力 " + s(pressing.get("pressure")) : "",
                "压装压力200-300 kN", false);
        
        String forgingDefect = forging != null ? s(forging.get("defect")) : "";
        addCheck(details, "锻造", "workshop1", forging != null,
                forging != null && inRange(forging.get("forgingTemp"), 1100, 1200)
                        && inRange(forging.get("pressure"), 750, 850)
                        && inRange(forging.get("holdTime"), 25, 35)
                        && !forgingDefect.contains("裂纹") && !forgingDefect.contains("断裂") && !forgingDefect.contains("严重"),
                forging != null ? "温度 " + s(forging.get("forgingTemp")) + "，压力 " + s(forging.get("pressure"))
                        + "，缺陷 " + (forgingDefect.isEmpty() ? "无" : forgingDefect) : "",
                "温度1100-1200℃，压力750-850t，无严重缺陷", true);
        
        addCheck(details, "钻中心孔", "workshop2", drilling != null,
                drilling != null && s(drilling.get("holeSize")).contains("mm")
                        && inRange(drilling.get("holeDepth"), 15, 15)
                        && inRange(drilling.get("equipmentSpeed"), 800, 1200),
                drilling != null ? "孔深 " + s(drilling.get("holeDepth")) + "，转速 " + s(drilling.get("equipmentSpeed")) : "",
                "孔深15mm，设备转速800-1200 RPM", false);
        
        addCheck(details, "调质热处理", "workshop2", heat != null,
                heat != null && inRange(heat.get("heatingTemp"), 850, 900)
                        && inRange(heat.get("holdTime"), 60, 90)
                        && inRange(heat.get("coolingRate"), 10, 20),
                heat != null ? "加热 " + s(heat.get("heatingTemp")) + "，保温 " + s(heat.get("holdTime"))
                        + "，冷却 " + s(heat.get("coolingRate")) : "",
                "加热850-900℃，保温60-90min，冷却10-20℃/s", false);
        
        addCheck(details, "粗车盘", "workshop2", turning != null,
                turning != null && inRange(turning.get("rotationSpeed"), 600, 1000),
                turning != null ? "转速 " + s(turning.get("rotationSpeed")) + "，公差 " + s(turning.get("tolerance")) : "",
                "切削转速600-1000 RPM", false);
        
        addCheck(details, "加工齿", "workshop2", gear != null,
                gear != null && inRange(gear.get("surfaceHardness"), 55, 62),
                gear != null ? "硬度 " + s(gear.get("surfaceHardness")) + "，精度 " + s(gear.get("gearAccuracy")) : "",
                "表面硬度HRC55-62", false);
        
        addCheck(details, "淬火", "workshop3", quenching != null,
                quenching != null && inRange(quenching.get("quenchingTemp"), 920, 950)
                        && notBlank(quenching.get("coolingMedium"))
                        && inRange(quenching.get("hardness"), 58, 65),
                quenching != null ? "温度 " + s(quenching.get("quenchingTemp")) + "，硬度 " + s(quenching.get("hardness")) : "",
                "淬火温度920-950℃，硬度HRC58-65", false);
        
        addCheck(details, "校直回火", "workshop3", straightening != null,
                straightening != null && inRange(straightening.get("straighteningForce"), 500, 800)
                        && inRange(straightening.get("temperingTemp"), 400, 450)
                        && inRange(straightening.get("holdTime"), 120, 180),
                straightening != null ? "校直力 " + s(straightening.get("straighteningForce")) + "，回火 " + s(straightening.get("temperingTemp")) : "",
                "校直力500-800kN，回火400-450℃", false);
        
        String defectLevel = inspection != null ? s(inspection.get("defectLevel")) : "";
        addCheck(details, "出厂检验", "workshop3", inspection != null,
                inspection != null && "无".equals(defectLevel),
                inspection != null ? "缺陷等级 " + (defectLevel.isEmpty() ? "未记录" : defectLevel) : "",
                "缺陷等级为无", true);
        
        addCheck(details, "精车孔", "workshop3", fineTurning != null,
                fineTurning != null && notBlank(fineTurning.get("tolerance")) && notBlank(fineTurning.get("holeAccuracy")),
                fineTurning != null ? "公差 " + s(fineTurning.get("tolerance")) + "，孔位精度 " + s(fineTurning.get("holeAccuracy")) : "",
                "公差与孔位精度已记录", false);
        
        addCheck(details, "喷漆", "workshop4", painting != null,
                painting != null && inRange(painting.get("paintThickness"), 70, 90)
                        && inRange(painting.get("sprayPressure"), 3, 6),
                painting != null ? "漆膜厚度 " + s(painting.get("paintThickness")) + "，喷涂压力 " + s(painting.get("sprayPressure")) : "",
                "漆膜厚度70-90μm，压力0.3-0.6MPa", false);
        
        addCheck(details, "包装", "workshop4", packing != null,
                packing != null && notBlank(packing.get("packTime")) && notBlank(packing.get("packOperator")),
                packing != null ? "包装时间 " + s(packing.get("packTime")) + "，操作员 " + s(packing.get("packOperator")) : "",
                "包装时间与操作员已记录", false);
        
        addCheck(details, "成品终检", "workshop4", quality != null,
                quality != null && num(quality.get("crackCount")) == 0 && num(quality.get("scratchCount")) == 0,
                quality != null ? "合格 " + s(quality.get("qualifiedCount")) + "，划痕 " + s(quality.get("scratchCount"))
                        + "，裂痕 " + s(quality.get("crackCount")) : "",
                "无划痕、无裂痕", true);
        
        double scoreSum = 0;
        List<String> problemWorkshops = new ArrayList<>();
        boolean criticalFailed = false;
        for (Map<String, Object> d : details) {
            String r = s(d.get("result"));
            if ("通过".equals(r)) {
                scoreSum += 1.0;
            } else if ("未上链".equals(r)) {
                scoreSum += 0.5;
            } else {
                if (Boolean.TRUE.equals(d.get("critical"))) criticalFailed = true;
                String ws = s(d.get("workshop"));
                if (!problemWorkshops.contains(ws)) problemWorkshops.add(ws);
            }
        }
        int score = (int) Math.round(scoreSum * 100 / details.size());
        boolean passed = score >= 85 && !criticalFailed;
        
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("score", score);
        result.put("certificationStatus", passed ? "认证通过" : "认证不通过");
        result.put("certificationTime", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        result.put("details", details);
        result.put("hasIssue", !problemWorkshops.isEmpty());
        result.put("problemWorkshops", problemWorkshops);
        return result;
    }
    
    private void addCheck(List<Map<String, Object>> details, String item, String workshop,
                          boolean onChain, boolean ok, String value, String standard, boolean critical) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("item", item);
        d.put("workshop", workshop);
        d.put("result", !onChain ? "未上链" : (ok ? "通过" : "未通过"));
        d.put("value", value);
        d.put("standard", standard);
        d.put("critical", critical);
        details.add(d);
    }
    
    private String buildRuleSummary(Map<String, Object> ruleResult) {
        int passed = 0, failed = 0, missing = 0;
        List<String> failedItems = new ArrayList<>();
        for (Map<String, Object> d : (List<Map<String, Object>>) ruleResult.get("details")) {
            switch (s(d.get("result"))) {
                case "通过" -> passed++;
                case "未通过" -> {
                    failed++;
                    failedItems.add(s(d.get("item")));
                }
                default -> missing++;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("共核验14项链上工序数据：通过").append(passed)
          .append("项、未通过").append(failed).append("项、未上链").append(missing).append("项。");
        if (!failedItems.isEmpty()) {
            sb.append("不合格项：").append(String.join("、", failedItems)).append("。");
        }
        sb.append("认证得分").append(ruleResult.get("score")).append("分，")
          .append("认证不通过".equals(ruleResult.get("certificationStatus")) ? "建议复核相关工序记录。" : "产品溯源链完整性良好。");
        return sb.toString();
    }
    
    private String buildWorkshopAnalysisPrompt(Map<String, Object> productData) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个专业的工业生产质量分析专家。请分析以下产品的各车间工序数据，判断是否存在问题，并指出可能有问题的车间。\n\n");
        prompt.append("产品ID: ").append(productData.get("productId")).append("\n\n");
        
        Map<String, Object> ws1 = getMap(productData, "workshop1");
        if (ws1 != null) {
            prompt.append("① 一车间（锻造）\n");
            Map<String, Object> forging = getMap(ws1, "forging");
            if (forging != null) {
                prompt.append("  锻造: 温度=").append(forging.get("forgingTemp"))
                      .append(", 缺陷=").append(forging.get("defect")).append("\n");
            }
        }
        
        Map<String, Object> ws2 = getMap(productData, "workshop2");
        if (ws2 != null) {
            prompt.append("② 二车间（切削热处理）\n");
            Map<String, Object> turning = getMap(ws2, "turning");
            if (turning != null) {
                prompt.append("  粗车盘: 转速=").append(turning.get("rotationSpeed"))
                      .append(", 公差=").append(turning.get("tolerance")).append("\n");
            }
            Map<String, Object> gear = getMap(ws2, "gear");
            if (gear != null) {
                prompt.append("  加工齿: 表面硬度=").append(gear.get("surfaceHardness")).append("\n");
            }
        }
        
        Map<String, Object> ws3 = getMap(productData, "workshop3");
        if (ws3 != null) {
            prompt.append("③ 三车间（机加工）\n");
            Map<String, Object> inspection = getMap(ws3, "inspection");
            if (inspection != null) {
                prompt.append("  检验: 缺陷等级=").append(inspection.get("defectLevel")).append("\n");
            }
        }
        
        Map<String, Object> ws4 = getMap(productData, "workshop4");
        if (ws4 != null) {
            prompt.append("④ 四车间（涂装包装）\n");
            Map<String, Object> quality = getMap(ws4, "quality");
            if (quality != null) {
                prompt.append("  终检: 划痕=").append(quality.get("scratchCount"))
                      .append(", 裂痕=").append(quality.get("crackCount")).append("\n");
            }
        }
        
        prompt.append("\n请用60字以内中文给出结论，只描述是否存在问题及问题环节，不要输出JSON。");
        return prompt.toString();
    }
}
