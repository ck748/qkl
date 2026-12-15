package com.ggbond.defectdetection.chain.controller;

import com.ggbond.defectdetection.chain.common.AbstractChainClientProvider;
import com.ggbond.defectdetection.chain.common.ConsortiumChainClientProvider;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 双链查询接口。
 *
 * <p>提供连接状态与区块高度查询，节点不可达时返回明确错误而不是 500。</p>
 */
@RestController
@RequestMapping("/api/chain")
@Slf4j
public class ChainController {

    @Autowired
    private PrivateChainClientProvider privateChain;

    @Autowired
    private ConsortiumChainClientProvider consortiumChain;

    /**
     * 两条链的连接状态
     */
    @GetMapping("/status")
    public Result status() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("private", describe(privateChain));
        data.put("consortium", describe(consortiumChain));
        return Result.success("获取链状态成功", data);
    }

    /**
     * 指定链的区块高度
     *
     * @param chain private 或 consortium
     */
    @GetMapping("/{chain}/blockNumber")
    public Result blockNumber(@PathVariable String chain) {
        AbstractChainClientProvider provider = providerOf(chain);
        if (provider == null) {
            return Result.fail("未知的链: " + chain + "（可选 private / consortium）");
        }
        if (!provider.isEnabled()) {
            return Result.fail(provider.chainLabel() + "未启用");
        }
        Long height = provider.getBlockNumber();
        if (height == null) {
            return Result.fail(provider.chainLabel() + "节点不可达: " + provider.getPeers()
                    + "，原因: " + provider.getLastError());
        }
        return Result.success("获取区块高度成功", height);
    }

    private AbstractChainClientProvider providerOf(String chain) {
        if ("private".equalsIgnoreCase(chain) || "private-chain".equalsIgnoreCase(chain)) {
            return privateChain;
        }
        if ("consortium".equalsIgnoreCase(chain) || "consortium-chain".equalsIgnoreCase(chain)) {
            return consortiumChain;
        }
        return null;
    }

    private Map<String, Object> describe(AbstractChainClientProvider provider) {
        Map<String, Object> info = new HashMap<>();
        info.put("name", provider.chainName());
        info.put("label", provider.chainLabel());
        info.put("enabled", provider.isEnabled());
        info.put("peers", provider.getPeers());
        Long height = provider.getBlockNumber();
        info.put("available", height != null);
        info.put("blockNumber", height);
        info.put("error", provider.getLastError());
        return info;
    }
}
