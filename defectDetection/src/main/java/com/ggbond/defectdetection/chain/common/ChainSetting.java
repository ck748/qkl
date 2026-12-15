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
     * 是否启用该链（关闭时不创建 Client，后端照常启动）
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
