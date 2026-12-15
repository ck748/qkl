package com.ggbond.defectdetection.chain.privatechain.service;

import java.lang.Exception;
import java.lang.String;
import java.util.Arrays;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetFineTurningDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetFullFineTurningDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetFullInspectionDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetFullQuenchingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetFullStraighteningDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetHardnessValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetHoldTimeValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetInspectionDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetQuenchingDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetQuenchingTempValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetStraighteningDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetStraighteningForceValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeGetTemperingTempValueInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeHasDataInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeMarkAsReworkInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeMarkAsScrapInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeReceiveProductsInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeRecordFineTurningInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeRecordInspectionInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeRecordQuenchingInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.WorkshopThreeRecordStraighteningInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("privateChainWorkshopThreeService")
@NoArgsConstructor
@Data
public class WorkshopThreeService {
  public static final String ABI = ChainResourceUtil.read("chain/private-chain/abi/WorkshopThree.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/private-chain/bin/ecc/WorkshopThree.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/private-chain/bin/sm/WorkshopThree.bin");

  @Value("${chain.private-chain.contract.workshop-three}")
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

public CallResponse getFullQuenchingData(WorkshopThreeGetFullQuenchingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullQuenchingData", input.toArgs());
  }

  public CallResponse getHardnessValue(WorkshopThreeGetHardnessValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHardnessValue", input.toArgs());
  }

  public TransactionResponse recordInspection(WorkshopThreeRecordInspectionInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordInspection", input.toArgs());
  }

  public CallResponse getInspectionData(WorkshopThreeGetInspectionDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getInspectionData", input.toArgs());
  }

  public TransactionResponse recordStraightening(WorkshopThreeRecordStraighteningInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordStraightening", input.toArgs());
  }

  public TransactionResponse recordFineTurning(WorkshopThreeRecordFineTurningInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordFineTurning", input.toArgs());
  }

  public CallResponse getProcess() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProcess", Arrays.asList());
  }

  public CallResponse hasData(WorkshopThreeHasDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "hasData", input.toArgs());
  }

  public CallResponse getProductionStats() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getProductionStats", Arrays.asList());
  }

  public TransactionResponse receiveProducts(WorkshopThreeReceiveProductsInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "receiveProducts", input.toArgs());
  }

  public CallResponse getStraighteningData(WorkshopThreeGetStraighteningDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getStraighteningData", input.toArgs());
  }

  public CallResponse getQuenchingData(WorkshopThreeGetQuenchingDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getQuenchingData", input.toArgs());
  }

  public TransactionResponse markAsRework(WorkshopThreeMarkAsReworkInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "markAsRework", input.toArgs());
  }

  public CallResponse getFullStraighteningData(WorkshopThreeGetFullStraighteningDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullStraighteningData", input.toArgs());
  }

  public CallResponse getStraighteningForceValue(WorkshopThreeGetStraighteningForceValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getStraighteningForceValue", input.toArgs());
  }

  public CallResponse getFineTurningData(WorkshopThreeGetFineTurningDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFineTurningData", input.toArgs());
  }

  public CallResponse getFullFineTurningData(WorkshopThreeGetFullFineTurningDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullFineTurningData", input.toArgs());
  }

  public TransactionResponse recordQuenching(WorkshopThreeRecordQuenchingInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordQuenching", input.toArgs());
  }

  public CallResponse getTemperingTempValue(WorkshopThreeGetTemperingTempValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getTemperingTempValue", input.toArgs());
  }

  public TransactionResponse markAsScrap(WorkshopThreeMarkAsScrapInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "markAsScrap", input.toArgs());
  }

  public CallResponse getFullInspectionData(WorkshopThreeGetFullInspectionDataInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getFullInspectionData", input.toArgs());
  }

  public CallResponse getHoldTimeValue(WorkshopThreeGetHoldTimeValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHoldTimeValue", input.toArgs());
  }

  public CallResponse getQuenchingTempValue(WorkshopThreeGetQuenchingTempValueInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getQuenchingTempValue", input.toArgs());
  }
}
