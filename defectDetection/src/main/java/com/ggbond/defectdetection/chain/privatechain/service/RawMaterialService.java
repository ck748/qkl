package com.ggbond.defectdetection.chain.privatechain.service;

import java.lang.Exception;
import java.lang.String;
import java.util.Arrays;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialBatchExistsInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialCreateMaterialBatchInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialGetBatchByIndexInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialGetBatchIdBySNInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialGetBatchInfoBySNInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialGetBatchInfoInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialSnExistsInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.RawMaterialUseMaterialInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("privateChainRawMaterialService")
@NoArgsConstructor
@Data
public class RawMaterialService {
  public static final String ABI = ChainResourceUtil.read("chain/private-chain/abi/RawMaterial.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/private-chain/bin/ecc/RawMaterial.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/private-chain/bin/sm/RawMaterial.bin");

  @Value("${chain.private-chain.contract.raw-material}")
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

public CallResponse getBatchInfoBySN(RawMaterialGetBatchInfoBySNInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchInfoBySN", input.toArgs());
  }

  public CallResponse getBatchByIndex(RawMaterialGetBatchByIndexInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchByIndex", input.toArgs());
  }

  public CallResponse getAllBatchIds() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getAllBatchIds", Arrays.asList());
  }

  public CallResponse getBatchIdBySN(RawMaterialGetBatchIdBySNInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchIdBySN", input.toArgs());
  }

  public CallResponse getBatchCount() throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchCount", Arrays.asList());
  }

  public CallResponse batchExists(RawMaterialBatchExistsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "batchExists", input.toArgs());
  }

  public TransactionResponse useMaterial(RawMaterialUseMaterialInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "useMaterial", input.toArgs());
  }

  public CallResponse getBatchInfo(RawMaterialGetBatchInfoInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getBatchInfo", input.toArgs());
  }

  public TransactionResponse createMaterialBatch(RawMaterialCreateMaterialBatchInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "createMaterialBatch", input.toArgs());
  }

  public CallResponse snExists(RawMaterialSnExistsInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "snExists", input.toArgs());
  }
}
