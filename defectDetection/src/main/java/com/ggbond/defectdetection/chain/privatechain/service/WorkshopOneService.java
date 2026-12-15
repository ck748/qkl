package com.ggbond.defectdetection.chain.privatechain.service;

import java.lang.Exception;
import java.lang.String;
import java.util.Arrays;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetCuttingDetailsInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetCuttingMaterialBatchInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetCuttingSpeedValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetForgingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetForgingTempValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetFullCuttingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetFullForgingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetHoldTimeValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetMaterialBatchStatsInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetPressingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneGetPressureValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneHasDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneReceiveMaterialInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneRecordCuttingInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneRecordForgingInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopOneRecordPressingInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("privateChainWorkshopOneService")
@NoArgsConstructor
@Data
public class WorkshopOneService {
  public static final String ABI = ChainResourceUtil.read("chain/private-chain/abi/WorkshopOne.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/private-chain/bin/ecc/WorkshopOne.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/private-chain/bin/sm/WorkshopOne.bin");

  @Value("${chain.private-chain.contract.workshop-one}")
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

public CallResponse getProductionStats() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProductionStats", Arrays.asList());
  }

  public CallResponse getForgingTempValue(WorkshopOneGetForgingTempValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getForgingTempValue", input.toArgs());
  }

  public TransactionResponse recordCutting(WorkshopOneRecordCuttingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordCutting", input.toArgs());
  }

  public CallResponse getPressureValue(WorkshopOneGetPressureValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPressureValue", input.toArgs());
  }

  public CallResponse getFullForgingData(WorkshopOneGetFullForgingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullForgingData", input.toArgs());
  }

  public CallResponse hasData(WorkshopOneHasDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "hasData", input.toArgs());
  }

  public TransactionResponse receiveMaterial(WorkshopOneReceiveMaterialInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "receiveMaterial", input.toArgs());
  }

  public CallResponse getProcess() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProcess", Arrays.asList());
  }

  public CallResponse getCuttingSpeedValue(WorkshopOneGetCuttingSpeedValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getCuttingSpeedValue", input.toArgs());
  }

  public CallResponse getForgingData(WorkshopOneGetForgingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getForgingData", input.toArgs());
  }

  public TransactionResponse recordForging(WorkshopOneRecordForgingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordForging", input.toArgs());
  }

  public CallResponse getCuttingDetails(WorkshopOneGetCuttingDetailsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getCuttingDetails", input.toArgs());
  }

  public CallResponse getMaterialBatchStats(WorkshopOneGetMaterialBatchStatsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getMaterialBatchStats", input.toArgs());
  }

  public CallResponse getFullCuttingData(WorkshopOneGetFullCuttingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullCuttingData", input.toArgs());
  }

  public CallResponse getCuttingMaterialBatch(WorkshopOneGetCuttingMaterialBatchInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getCuttingMaterialBatch", input.toArgs());
  }

  public TransactionResponse recordPressing(WorkshopOneRecordPressingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordPressing", input.toArgs());
  }

  public CallResponse getHoldTimeValue(WorkshopOneGetHoldTimeValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHoldTimeValue", input.toArgs());
  }

  public CallResponse getPressingData(WorkshopOneGetPressingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getPressingData", input.toArgs());
  }
}
