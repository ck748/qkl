package com.ggbond.defectdetection.chain.common;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 双链配置。
 *
 * <p>对应 application.yaml 中的 chain.private-chain 与 chain.consortium-chain。</p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "chain")
public class ChainProperties {

    /**
     * 私有链（7 个合约：Workshop 一/二/三/四、RawMaterial、VideoHash、SimpleHashRegistry）
     */
    private ChainSetting privateChain = new ChainSetting();

    /**
     * 联盟链（2 个合约：WorkshopFour、RawMaterial）
     */
    private ChainSetting consortiumChain = new ChainSetting();
}
