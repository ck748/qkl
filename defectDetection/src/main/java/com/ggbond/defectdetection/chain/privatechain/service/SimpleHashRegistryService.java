package com.ggbond.defectdetection.chain.privatechain.service;

import java.lang.Exception;
import java.lang.String;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.privatechain.model.bo.SimpleHashRegistryGetHashRecordInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.SimpleHashRegistryStoreHashInputBO;
import com.ggbond.defectdetection.chain.privatechain.model.bo.SimpleHashRegistryVerifyHashAndGetBlockIdInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("privateChainSimpleHashRegistryService")
@NoArgsConstructor
@Data
public class SimpleHashRegistryService {
  public static final String ABI = ChainResourceUtil.read("chain/private-chain/abi/SimpleHashRegistry.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/private-chain/bin/ecc/SimpleHashRegistry.bin");

  public static final String SM_BINARY = ChainResourceUtil.read("chain/private-chain/bin/sm/SimpleHashRegistry.bin");

  @Value("${chain.private-chain.contract.simple-hash-registry}")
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

public CallResponse verifyHashAndGetBlockId(SimpleHashRegistryVerifyHashAndGetBlockIdInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "verifyHashAndGetBlockId", input.toArgs());
  }

  public TransactionResponse storeHash(SimpleHashRegistryStoreHashInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "storeHash", input.toArgs());
  }

  public CallResponse getHashRecord(SimpleHashRegistryGetHashRecordInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getHashRecord", input.toArgs());
  }
}
