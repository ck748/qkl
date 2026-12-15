package com.ggbond.defectdetection.chain.common;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * 单条链的连接与合约配置。
 */
@Data
public class ChainSetting {

    /**
     * 区块链节点连接开关。
     * <p>true：后端启动阶段主动连接节点（正常启动，非懒加载），连不上直接启动失败报错；</p>
     * <p>false：完全不依赖区块链节点，不创建 Client，后端照常启动。</p>
     */
    private boolean enabled = false;

    /**
     * 节点 channel 地址，多个用逗号分隔，例如 127.0.0.1:5003
     */
    private String peers;

    /**
     * 群组 ID
     */
    private int groupId = 1;

    /**
     * 证书目录，classpath 相对路径，例如 chain/private-chain/conf
     */
    private String certPath;

    /**
     * 交易私钥（hex，可带 0x 前缀；多个用逗号分隔时取第一个）
     */
    private String hexPrivateKey;

    /**
     * 合约地址，key 为 kebab-case 合约名，例如 workshop-one / raw-material
     */
    private Map<String, String> contract = new HashMap<>();
}
