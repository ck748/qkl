package com.ggbond.defectdetection.chain.consortiumchain.service;

import java.lang.Exception;
import java.lang.String;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.HalfShaftQualityGetQualityRecordInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.HalfShaftQualityHasRecordInputBO;
import com.ggbond.defectdetection.chain.consortiumchain.model.bo.HalfShaftQualityRecordQualifiedShaftInputBO;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.model.dto.CallResponse;
import org.fisco.bcos.sdk.transaction.model.dto.TransactionResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.ConsortiumChainClientProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service("consortiumChainHalfShaftQualityService")
@NoArgsConstructor
@Data
public class HalfShaftQualityService {
  public static final String ABI = ChainResourceUtil.read("chain/consortium-chain/abi/HalfShaftQuality.abi");

  public static final String BINARY = ChainResourceUtil.read("chain/consortium-chain/bin/ecc/HalfShaftQuality.bin");

  @Value("${chain.consortium-chain.contract.half-shaft-quality:}")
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

  public TransactionResponse recordQualifiedShaft(HalfShaftQualityRecordQualifiedShaftInputBO input) throws Exception {
    return txProcessor().sendTransactionAndGetResponse(this.address, ABI, "recordQualifiedShaft", input.toArgs());
  }

  public CallResponse getQualityRecord(HalfShaftQualityGetQualityRecordInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "getQualityRecord", input.toArgs());
  }

  public CallResponse hasRecord(HalfShaftQualityHasRecordInputBO input) throws Exception {
    return txProcessor().sendCall(client().getCryptoSuite().getCryptoKeyPair().getAddress(), this.address, ABI, "hasRecord", input.toArgs());
  }
}
