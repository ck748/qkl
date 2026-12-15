package com.ggbond.defectdetection.chain.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 私有链客户端提供者（7 个合约：Workshop 一/二/三/四、RawMaterial、VideoHash、SimpleHashRegistry）
 */
@Component
public class PrivateChainClientProvider extends AbstractChainClientProvider {

    @Autowired
    private ChainProperties properties;

    @Override
    protected ChainSetting setting() {
        return properties.getPrivateChain();
    }

    @Override
    public String chainName() {
        return "private-chain";
    }

    @Override
    public String chainLabel() {
        return "私有链";
    }
}
