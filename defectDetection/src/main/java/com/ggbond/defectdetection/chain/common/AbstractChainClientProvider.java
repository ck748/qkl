package com.ggbond.defectdetection.chain.common;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.fisco.bcos.sdk.BcosSDK;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.config.ConfigOption;
import org.fisco.bcos.sdk.config.model.ConfigProperty;
import org.fisco.bcos.sdk.transaction.manager.AssembleTransactionProcessor;
import org.fisco.bcos.sdk.transaction.manager.TransactionProcessorFactory;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * 链客户端提供者。
 *
 * <p>正常启动（非懒加载）：{@code enabled=true} 时在 Spring 启动阶段主动连接节点，
 * 连不上直接让容器启动失败报错；{@code enabled=false} 时不创建 Client，后端不依赖区块链节点。</p>
 */
@Slf4j
public abstract class AbstractChainClientProvider {

    private volatile Client client;
    private volatile AssembleTransactionProcessor txProcessor;
    private volatile String lastError;

    /**
     * 该链的配置
     */
    protected abstract ChainSetting setting();

    /**
     * 链标识，用于日志与证书临时目录
     */
    public abstract String chainName();

    /**
     * 链中文名，用于报错提示
     */
    public abstract String chainLabel();

    public boolean isEnabled() {
        return setting() != null && setting().isEnabled();
    }

    /**
     * 启动阶段连接节点：开关开启时连不上直接让 Spring 启动失败
     */
    @PostConstruct
    public void connectOnStartup() {
        if (!isEnabled()) {
            lastError = chainLabel() + "未启用（区块链节点连接开关已关闭）";
            log.info("⏭️  [{}] 区块链节点连接开关已关闭, 跳过连接", chainName());
            return;
        }
        if (getClient() == null) {
            throw new IllegalStateException(chainLabel() + "节点连接失败(连接开关已开启, 节点 "
                    + getPeers() + "): " + lastError);
        }
    }

    public String getPeers() {
        return setting() == null ? null : setting().getPeers();
    }

    public String getLastError() {
        return lastError;
    }

    /**
     * 获取 Client，未启用或连接失败时返回 null
     */
    public synchronized Client getClient() {
        if (client != null) {
            return client;
        }
        if (!isEnabled()) {
            lastError = chainLabel() + "未启用";
            return null;
        }
        try {
            Client created = buildClient();
            this.txProcessor = TransactionProcessorFactory.createAssembleTransactionProcessor(
                    created, created.getCryptoSuite().getCryptoKeyPair());
            this.client = created;
            this.lastError = null;
            log.info("✅ [{}] 连接成功, 节点={}, 群组={}, 区块高度={}, 交易地址={}",
                    chainName(), getPeers(), setting().getGroupId(),
                    created.getBlockNumber().getBlockNumber(),
                    created.getCryptoSuite().getCryptoKeyPair().getAddress());
            return created;
        } catch (Exception e) {
            this.lastError = e.getMessage();
            log.error("❌ [{}] 连接失败(节点 {}): {}", chainName(), getPeers(), e.getMessage());
            return null;
        }
    }

    /**
     * 获取交易处理器，节点不可达时返回 null
     */
    public AssembleTransactionProcessor getTxProcessor() {
        return getClient() == null ? null : txProcessor;
    }

    /**
     * 节点是否可用
     */
    public boolean isAvailable() {
        Client c = getClient();
        if (c == null) {
            return false;
        }
        try {
            c.getBlockNumber();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 当前区块高度，节点不可达时返回 null
     */
    public Long getBlockNumber() {
        Client c = getClient();
        if (c == null) {
            return null;
        }
        try {
            return c.getBlockNumber().getBlockNumber().longValue();
        } catch (Exception e) {
            log.error("[{}] 获取区块高度失败: {}", chainName(), e.getMessage());
            return null;
        }
    }

    private Client buildClient() throws Exception {
        ChainSetting s = setting();

        ConfigProperty property = new ConfigProperty();

        Map<String, Object> network = new HashMap<>();
        network.put("peers", Arrays.asList(s.getPeers().split(",")));
        property.setNetwork(network);

        Map<String, Object> cryptoMaterial = new HashMap<>();
        cryptoMaterial.put("certPath", ChainCertResolver.resolve(s.getCertPath(), chainName()));
        property.setCryptoMaterial(cryptoMaterial);

        Client created = new BcosSDK(new ConfigOption(property)).getClient(s.getGroupId());

        String privateKey = s.getHexPrivateKey();
        if (privateKey != null && !privateKey.isBlank()) {
            privateKey = privateKey.trim();
            if (privateKey.contains(",")) {
                privateKey = privateKey.split(",")[0].trim();
            }
            if (privateKey.startsWith("0x") || privateKey.startsWith("0X")) {
                privateKey = privateKey.substring(2);
            }
            created.getCryptoSuite().setCryptoKeyPair(created.getCryptoSuite().createKeyPair(privateKey));
        }
        return created;
    }
}
