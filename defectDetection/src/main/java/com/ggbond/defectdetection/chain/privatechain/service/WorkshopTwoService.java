package com.ggbond.defectdetection.chain.privatechain.service;

import java.lang.Exception;
import java.lang.String;
import java.util.Arrays;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetCoolingRateValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetDrillingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetEquipmentSpeedValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetFeedRateValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetFullDrillingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetFullGearProcessingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetFullHeatTreatmentDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetFullTurningDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetGearProcessingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetHeatTreatmentDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetHeatingTempValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetHoldTimeValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetHoleDepthValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetRotationSpeedValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetSurfaceHardnessValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoGetTurningDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoHasDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoMarkAsScrapInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoMarkAsScrapWithReasonInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoReceiveProductsInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoRecordDrillingInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoRecordGearProcessingInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoRecordHeatTreatmentInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopTwoRecordTurningInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("privateChainWorkshopTwoService")
@NoArgsConstructor
@Data
public class WorkshopTwoService {
  public static final String ABI = ChainResourceUtil.read("chain/private-chain/abi/WorkshopTwo.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/private-chain/bin/ecc/WorkshopTwo.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/private-chain/bin/sm/WorkshopTwo.bin");

  @Value("${chain.private-chain.contract.workshop-two}")
  private String address;

  @Autowired
  private PrivateChainClientProvider chainProvider;

  private Client client() {
    Client c = chainProvider.getClient();
    if (c == null) {
      throw new IllegalStateException("私有链节点不可达: " + chainProvider.getPeers());
    }
    return c;
  }

  private AssembleTransactionProcessor txProcessor() {
    AssembleTransactionProcessor p = chainProvider.getTxProcessor();
    if (p == null) {
      throw new IllegalStateException("私有链节点不可达: " + chainProvider.getPeers());
    }
    return p;
  }

public CallResponse getFullDrillingData(WorkshopTwoGetFullDrillingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullDrillingData", input.toArgs());
  }

  public CallResponse getCoolingRateValue(WorkshopTwoGetCoolingRateValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getCoolingRateValue", input.toArgs());
  }

  public TransactionResponse recordHeatTreatment(WorkshopTwoRecordHeatTreatmentInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordHeatTreatment", input.toArgs());
  }

  public CallResponse getGearProcessingData(WorkshopTwoGetGearProcessingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getGearProcessingData", input.toArgs());
  }

  public CallResponse hasData(WorkshopTwoHasDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "hasData", input.toArgs());
  }

  public CallResponse getFullHeatTreatmentData(WorkshopTwoGetFullHeatTreatmentDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullHeatTreatmentData", input.toArgs());
  }

  public TransactionResponse recordDrilling(WorkshopTwoRecordDrillingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordDrilling", input.toArgs());
  }

  public CallResponse getHoleDepthValue(WorkshopTwoGetHoleDepthValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHoleDepthValue", input.toArgs());
  }

  public TransactionResponse markAsScrapWithReason(WorkshopTwoMarkAsScrapWithReasonInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "markAsScrapWithReason", input.toArgs());
  }

  public CallResponse getHeatTreatmentData(WorkshopTwoGetHeatTreatmentDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHeatTreatmentData", input.toArgs());
  }

  public CallResponse getFullTurningData(WorkshopTwoGetFullTurningDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullTurningData", input.toArgs());
  }

  public CallResponse getTurningData(WorkshopTwoGetTurningDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getTurningData", input.toArgs());
  }

  public CallResponse getDrillingData(WorkshopTwoGetDrillingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getDrillingData", input.toArgs());
  }

  public CallResponse getFullGearProcessingData(WorkshopTwoGetFullGearProcessingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullGearProcessingData", input.toArgs());
  }

  public CallResponse getSurfaceHardnessValue(WorkshopTwoGetSurfaceHardnessValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getSurfaceHardnessValue", input.toArgs());
  }

  public CallResponse getHeatingTempValue(WorkshopTwoGetHeatingTempValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHeatingTempValue", input.toArgs());
  }

  public CallResponse getProcess() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProcess", Arrays.asList());
  }

  public TransactionResponse receiveProducts(WorkshopTwoReceiveProductsInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "receiveProducts", input.toArgs());
  }

  public CallResponse getRotationSpeedValue(WorkshopTwoGetRotationSpeedValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getRotationSpeedValue", input.toArgs());
  }

  public CallResponse getFeedRateValue(WorkshopTwoGetFeedRateValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFeedRateValue", input.toArgs());
  }

  public TransactionResponse recordGearProcessing(WorkshopTwoRecordGearProcessingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordGearProcessing", input.toArgs());
  }

  public CallResponse getProductionStats() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProductionStats", Arrays.asList());
  }

  public TransactionResponse markAsScrap(WorkshopTwoMarkAsScrapInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "markAsScrap", input.toArgs());
  }

  public CallResponse getHoldTimeValue(WorkshopTwoGetHoldTimeValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHoldTimeValue", input.toArgs());
  }

  public TransactionResponse recordTurning(WorkshopTwoRecordTurningInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordTurning", input.toArgs());
  }

  public CallResponse getEquipmentSpeedValue(WorkshopTwoGetEquipmentSpeedValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getEquipmentSpeedValue", input.toArgs());
  }
}
