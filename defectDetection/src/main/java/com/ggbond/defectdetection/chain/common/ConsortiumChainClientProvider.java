package com.ggbond.defectdetection.chain.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 联盟链客户端提供者（2 个合约：WorkshopFour、RawMaterial）
 */
@Component
public class ConsortiumChainClientProvider extends AbstractChainClientProvider {

    @Autowired
    private ChainProperties properties;

    @Override
    protected ChainSetting setting() {
        return properties.getConsortiumChain();
    }

    @Override
    public String chainName() {
        return "consortium-chain";
    }

    @Override
    public String chainLabel() {
        return "联盟链";
    }
}
