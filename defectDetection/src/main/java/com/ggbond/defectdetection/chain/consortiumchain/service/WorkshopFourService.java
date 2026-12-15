package com.ggbond.defectdetection.chain.consortiumchain.service;

import java.lang.Exception;
import java.lang.String;
import java.util.Arrays;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetFullPackingDataInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetFullPaintingDataInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetPackTimeValueInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetPackingDataInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetPaintBatchByIndexInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetPaintBatchStatsInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetPaintThicknessValueInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetPaintingDataInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetQualityInspectionDataInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourGetSprayPressureValueInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourHasDataInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourHasPaintBatchInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourIsInspectedInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourReceiveProductsInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourRecordPackingInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourRecordPaintingInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourRecordQualityInspectionBatchInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.WorkshopFourRecordQualityInspectionSingleInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.ConsortiumChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("consortiumChainWorkshopFourService")
@NoArgsConstructor
@Data
public class WorkshopFourService {
  public static final String ABI = ChainResourceUtil.read("chain/consortium-chain/abi/WorkshopFour.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/consortium-chain/bin/ecc/WorkshopFour.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/consortium-chain/bin/sm/WorkshopFour.bin");

  @Value("${chain.consortium-chain.contract.workshop-four}")
  private String address;

  @Autowired
  private ConsortiumChainClientProvider chainProvider;

  private Client client() {
    Client c = chainProvider.getClient();
    if (c == null) {
      throw new IllegalStateException("联盟链节点不可达: " + chainProvider.getPeers());
    }
    return c;
  }

  private AssembleTransactionProcessor txProcessor() {
    AssembleTransactionProcessor p = chainProvider.getTxProcessor();
    if (p == null) {
      throw new IllegalStateException("联盟链节点不可达: " + chainProvider.getPeers());
    }
    return p;
  }

public CallResponse getQualityInspectionData(WorkshopFourGetQualityInspectionDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getQualityInspectionData", input.toArgs());
  }

  public CallResponse getPackTimeValue(WorkshopFourGetPackTimeValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPackTimeValue", input.toArgs());
  }

  public CallResponse getProductionStats() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProductionStats", Arrays.asList());
  }

  public CallResponse getPaintBatchStats(WorkshopFourGetPaintBatchStatsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPaintBatchStats", input.toArgs());
  }

  public TransactionResponse recordPainting(WorkshopFourRecordPaintingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordPainting", input.toArgs());
  }

  public CallResponse getPaintBatchCount() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPaintBatchCount", Arrays.asList());
  }

  public CallResponse getPaintThicknessValue(WorkshopFourGetPaintThicknessValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPaintThicknessValue", input.toArgs());
  }

  public CallResponse getPaintingData(WorkshopFourGetPaintingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPaintingData", input.toArgs());
  }

  public CallResponse hasData(WorkshopFourHasDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "hasData", input.toArgs());
  }

  public TransactionResponse recordQualityInspectionSingle(WorkshopFourRecordQualityInspectionSingleInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordQualityInspectionSingle", input.toArgs());
  }

  public CallResponse isInspected(WorkshopFourIsInspectedInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "isInspected", input.toArgs());
  }

  public TransactionResponse receiveProducts(WorkshopFourReceiveProductsInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "receiveProducts", input.toArgs());
  }

  public CallResponse getQualityInspectionStats() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getQualityInspectionStats", Arrays.asList());
  }

  public CallResponse getProcess() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProcess", Arrays.asList());
  }

  public TransactionResponse recordPacking(WorkshopFourRecordPackingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordPacking", input.toArgs());
  }

  public CallResponse getPaintBatchByIndex(WorkshopFourGetPaintBatchByIndexInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPaintBatchByIndex", input.toArgs());
  }

  public CallResponse getFullPackingData(WorkshopFourGetFullPackingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullPackingData", input.toArgs());
  }

  public CallResponse getPackingData(WorkshopFourGetPackingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPackingData", input.toArgs());
  }

  public CallResponse getFullPaintingData(WorkshopFourGetFullPaintingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullPaintingData", input.toArgs());
  }

  public CallResponse getSprayPressureValue(WorkshopFourGetSprayPressureValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getSprayPressureValue", input.toArgs());
  }

  public CallResponse hasPaintBatch(WorkshopFourHasPaintBatchInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "hasPaintBatch", input.toArgs());
  }

  public TransactionResponse recordQualityInspectionBatch(WorkshopFourRecordQualityInspectionBatchInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordQualityInspectionBatch", input.toArgs());
  }
}
