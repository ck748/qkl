package com.ggbond.defectdetection.controller;

import com.ggbond.defectdetection.chain.privatechain.model.bo.*;
import com.ggbond.defectdetection.chain.privatechain.service.RawMaterialService;
import com.ggbond.defectdetection.chain.privatechain.service.WorkshopOneService;
import com.ggbond.defectdetection.chain.privatechain.service.WorkshopThreeService;
import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 溯源补数控制器（运维工具）
 * 将链上缺失的溯源数据按各合约质检规则阈值补写上报，供查询分析页面展示。
 * 仅限本机私有链使用，调用即产生真实链上交易。
 */
@RestController
@Slf4j
public class TraceSeedController {

    @Autowired
    @Qualifier("privateChainRawMaterialService")
    private RawMaterialService rawMaterialService;

    @Autowired
    @Qualifier("privateChainWorkshopOneService")
    private WorkshopOneService workshopOneService;

    @Autowired
    @Qualifier("privateChainWorkshopThreeService")
    private WorkshopThreeService workshopThreeService;

    @PostMapping("/api/trace/seed/{productId}")
    public Result seedTraceData(@PathVariable String productId) {
        log.info("开始补数上链: {}", productId);
        List<Map<String, Object>> steps = new ArrayList<>();

        // 原料批次键：与一车间切割数据 materialBatch（型号键）保持一致
        String modelKey = "SN-1";
        String batchId = "BATCH-20251217-01";

        // ① RawMaterial：创建原料批次（批次已存在则视为跳过）
        RawMaterialCreateMaterialBatchInputBO batch = new RawMaterialCreateMaterialBatchInputBO();
        batch.setBatchId(batchId);
        batch.setManufacturer("宝钢特钢");
        batch.setShaftBatch("40Cr-2025A");
        batch.setSn(modelKey);
        batch.setTotalQuantity(new BigInteger("500"));
        batch.setDestination("传动轴一车间");
        steps.add(runStep("RawMaterial.createMaterialBatch", () -> rawMaterialService.createMaterialBatch(batch)));

        // 一车间：切割 → 压花键 → 锻造（合约 require 链式依赖，覆盖重写）
        WorkshopOneRecordCuttingInputBO cutting = new WorkshopOneRecordCuttingInputBO();
        cutting.setSn(productId);
        cutting.setMaterialBatch(modelKey);
        cutting.setCutSize("Φ85mm×1500mm");
        cutting.setCutSpeed("120");
        cutting.setOperatorName("赵建国");
        steps.add(runStep("WorkshopOne.recordCutting", () -> workshopOneService.recordCutting(cutting)));

        WorkshopOneRecordPressingInputBO pressing = new WorkshopOneRecordPressingInputBO();
        pressing.setSn(productId);
        pressing.setPressure("250");
        pressing.setSplineSize("30mm×50mm");
        pressing.setEquipmentNo("YJA-03");
        steps.add(runStep("WorkshopOne.recordPressing", () -> workshopOneService.recordPressing(pressing)));

        WorkshopOneRecordForgingInputBO forging = new WorkshopOneRecordForgingInputBO();
        forging.setSn(productId);
        forging.setForgingTemp("1150");
        forging.setPressure("800");
        forging.setHoldTime("30");
        forging.setDefect("无");
        steps.add(runStep("WorkshopOne.recordForging", () -> workshopOneService.recordForging(forging)));

        // 三车间：淬火 → 校直回火 → 出厂检验 → 精车杆（合约 require 链式依赖）
        WorkshopThreeRecordQuenchingInputBO quenching = new WorkshopThreeRecordQuenchingInputBO();
        quenching.setSn(productId);
        quenching.setQuenchingTemp("935");
        quenching.setCoolingMedium("水溶性聚合物PAG");
        quenching.setHardness("62HRC");
        steps.add(runStep("WorkshopThree.recordQuenching", () -> workshopThreeService.recordQuenching(quenching)));

        WorkshopThreeRecordStraighteningInputBO straightening = new WorkshopThreeRecordStraighteningInputBO();
        straightening.setSn(productId);
        straightening.setStraighteningForce("650");
        straightening.setTemperingTemp("420");
        straightening.setHoldTime("150");
        steps.add(runStep("WorkshopThree.recordStraightening", () -> workshopThreeService.recordStraightening(straightening)));

        WorkshopThreeRecordInspectionInputBO inspection = new WorkshopThreeRecordInspectionInputBO();
        inspection.setSn(productId);
        inspection.setDefectLevel("无");
        inspection.setDefectPosition("无");
        inspection.setInspector("质检-李红");
        steps.add(runStep("WorkshopThree.recordInspection", () -> workshopThreeService.recordInspection(inspection)));

        WorkshopThreeRecordFineTurningInputBO fineTurning = new WorkshopThreeRecordFineTurningInputBO();
        fineTurning.setSn(productId);
        fineTurning.setTolerance("0.02mm");
        fineTurning.setHoleAccuracy("0.01mm");
        fineTurning.setEquipmentNo("JCS-07");
        steps.add(runStep("WorkshopThree.recordFineTurning", () -> workshopThreeService.recordFineTurning(fineTurning)));

        long failed = steps.stream().filter(s -> !"success".equals(s.get("status"))).count();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("productId", productId);
        data.put("steps", steps);
        data.put("failedCount", failed);
        if (failed > 0) {
            return Result.success("部分补数交易未成功，详见 steps", data);
        }
        return Result.success("补数上链完成", data);
    }

    private interface ChainCall {
        TransactionResponse call() throws Exception;
    }

    private Map<String, Object> runStep(String name, ChainCall call) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("step", name);
        try {
            TransactionResponse resp = call.call();
            org.fisco.bcos.sdk.model.TransactionReceipt receipt = resp.getTransactionReceipt();
            boolean ok = receipt != null && receipt.isStatusOK();
            step.put("status", ok ? "success" : "reverted");
            step.put("txHash", receipt == null ? null : receipt.getTransactionHash());
            if (!ok) {
                String err = receipt != null && receipt.getStatusMsg() != null
                        ? receipt.getStatusMsg() : resp.getReturnMessage();
                step.put("error", err);
            }
            log.info("补数 {} -> ok={} tx={}", name, ok, step.get("txHash"));
        } catch (Exception e) {
            step.put("status", "error");
            step.put("error", e.getMessage());
            log.warn("补数 {} 失败: {}", name, e.getMessage());
        }
        return step;
    }
}
