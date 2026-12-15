package com.ggbond.defectdetection.chain.consortiumchain.service;

import java.lang.Exception;
import java.lang.String;
import java.util.Arrays;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialBatchExistsInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialCanUseMaterialFromBatchInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialCanUseMaterialInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialCreateMaterialBatchInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialGetBatchByIndexInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialGetBatchIdsBySNInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialGetBatchInfoBySNInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialGetBatchInfoInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialGetTotalRemainingBySNInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialSnExistsInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialUseMaterialByBatchInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.RawMaterialUseMaterialInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.ConsortiumChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("consortiumChainRawMaterialService")
@NoArgsConstructor
@Data
public class RawMaterialService {
  public static final String ABI = ChainResourceUtil.read("chain/consortium-chain/abi/RawMaterial.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/consortium-chain/bin/ecc/RawMaterial.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/consortium-chain/bin/sm/RawMaterial.bin");

  @Value("${chain.consortium-chain.contract.raw-material}")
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

public CallResponse getTotalRemainingBySN(RawMaterialGetTotalRemainingBySNInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getTotalRemainingBySN", input.toArgs());
  }

  public TransactionResponse useMaterialByBatch(RawMaterialUseMaterialByBatchInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "useMaterialByBatch", input.toArgs());
  }

  public CallResponse getAllBatchIds() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getAllBatchIds", Arrays.asList());
  }

  public CallResponse canUseMaterial(RawMaterialCanUseMaterialInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "canUseMaterial", input.toArgs());
  }

  public TransactionResponse createMaterialBatch(RawMaterialCreateMaterialBatchInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "createMaterialBatch", input.toArgs());
  }

  public CallResponse snExists(RawMaterialSnExistsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "snExists", input.toArgs());
  }

  public CallResponse getBatchByIndex(RawMaterialGetBatchByIndexInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchByIndex", input.toArgs());
  }

  public CallResponse getBatchIdsBySN(RawMaterialGetBatchIdsBySNInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchIdsBySN", input.toArgs());
  }

  public CallResponse getBatchCount() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchCount", Arrays.asList());
  }

  public CallResponse getBatchInfoBySN(RawMaterialGetBatchInfoBySNInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchInfoBySN", input.toArgs());
  }

  public CallResponse batchExists(RawMaterialBatchExistsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "batchExists", input.toArgs());
  }

  public TransactionResponse useMaterial(RawMaterialUseMaterialInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "useMaterial", input.toArgs());
  }

  public CallResponse canUseMaterialFromBatch(RawMaterialCanUseMaterialFromBatchInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "canUseMaterialFromBatch", input.toArgs());
  }

  public CallResponse getBatchInfo(RawMaterialGetBatchInfoInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchInfo", input.toArgs());
  }
}
