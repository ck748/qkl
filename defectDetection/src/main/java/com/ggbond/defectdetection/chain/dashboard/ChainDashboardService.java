package com.ggbond.defectdetection.chain.dashboard;

import com.ggbond.defectdetection.chain.common.AbstractChainClientProvider;
import com.ggbond.defectdetection.chain.common.ChainProperties;
import com.ggbond.defectdetection.chain.common.ChainResourceUtil;
import com.ggbond.defectdetection.chain.common.ChainSetting;
import com.ggbond.defectdetection.chain.common.ConsortiumChainClientProvider;
import com.ggbond.defectdetection.chain.common.PrivateChainClientProvider;
import lombok.extern.slf4j.Slf4j;
import org.fisco.bcos.sdk.client.Client;
import org.fisco.bcos.sdk.client.protocol.response.BcosBlock;
import org.fisco.bcos.sdk.client.protocol.response.BcosTransactionReceipt;
import org.fisco.bcos.sdk.model.TransactionReceipt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 链上产数大屏数据服务：全部数值来自双链节点的真实查询。
 *
 * <p>内部维护每条链的区块快照（启动后增量同步），总览/趋势/区块列表/区块详情
 * 均从快照派生；交易回执状态与 ABI 解码结果带缓存，避免重复 RPC。</p>
 */
@Service
@Slf4j
public class ChainDashboardService {

    private static final long OVERVIEW_TTL_MS = 20_000L;
    private static final int RECEIPT_SAMPLE = 30;

    @Autowired
    private PrivateChainClientProvider privateChain;

    @Autowired
    private ConsortiumChainClientProvider consortiumChain;

    @Autowired
    private ChainProperties chainProperties;

    /** 单条链已同步的区块快照 */
    private static class Snapshot {
        long syncedUpTo = -1;
        final List<BlockInfo> blocks = new ArrayList<>();
    }

    private static class BlockInfo {
        long number;
        String hash;
        long tsMs;
        List<TxInfo> txs = new ArrayList<>();
    }

    private static class TxInfo {
        String hash;
        String from;
        String to;
        String input;
    }

    /**
     * 一条链的 ABI 解码器集合：按合约地址精确选择解码器（避免不同合约同选择子方法相互覆盖），
     * 地址未知时回退到合并解码器。
     */
    private static class ChainDecoders {
        final Map<String, AbiMethodDecoder> byAddress = new HashMap<>();
        final AbiMethodDecoder merged = new AbiMethodDecoder();

        AbiMethodDecoder forAddress(String to) {
            if (to == null) {
                return merged;
            }
            AbiMethodDecoder d = byAddress.get(to.toLowerCase());
            return d != null ? d : merged;
        }
    }

    private final Map<String, Snapshot> snapshots = new ConcurrentHashMap<>();
    private final Map<String, ChainDecoders> decoders = new ConcurrentHashMap<>();
    private final Map<String, Integer> receiptStatusCache = new ConcurrentHashMap<>();

    private Map<String, Object> overviewCache;
    private long overviewCacheAt;

    // ---------- 对外接口 ----------

    /**
     * 大屏总览：两条链的高度、今日上链、平均出块、交易成功率、活跃节点、最近产品ID
     */
    public Map<String, Object> overview() {
        if (overviewCache != null && System.currentTimeMillis() - overviewCacheAt < OVERVIEW_TTL_MS) {
            return overviewCache;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("private", chainOverview("private"));
        out.put("consortium", chainOverview("consortium"));
        out.put("generatedAt", System.currentTimeMillis());
        overviewCache = out;
        overviewCacheAt = System.currentTimeMillis();
        return out;
    }

    /**
     * 最近区块列表（新区块在前）
     */
    public List<Map<String, Object>> recentBlocks(String chain, int limit) {
        Snapshot snap = snapshot(chain);
        if (snap == null) {
            return null;
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = snap.blocks.size() - 1; i >= 0 && out.size() < limit; i--) {
            BlockInfo b = snap.blocks.get(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("number", b.number);
            m.put("hash", b.hash);
            m.put("timestamp", b.tsMs);
            m.put("txCount", b.txs.size());
            m.put("chain", chain);
            out.add(m);
        }
        return out;
    }

    /**
     * 上链趋势：按时间桶统计真实区块数与交易数
     *
     * @param range 1h / 24h / 7d / 30d
     */
    public Map<String, Object> trend(String chain, String range) {
        Snapshot snap = snapshot(chain);
        if (snap == null) {
            return null;
        }
        int bucketMin;
        int points;
        switch (range == null ? "1h" : range) {
            case "24h":
                bucketMin = 30;
                points = 48;
                break;
            case "7d":
                bucketMin = 360;
                points = 28;
                break;
            case "30d":
                bucketMin = 1440;
                points = 30;
                break;
            default:
                bucketMin = 1;
                points = 60;
                break;
        }
        long bucketMs = bucketMin * 60_000L;
        long now = System.currentTimeMillis();
        long start = now - bucketMs * points;
        int[] blockCounts = new int[points];
        int[] txCounts = new int[points];
        for (BlockInfo b : snap.blocks) {
            if (b.tsMs < start) {
                continue;
            }
            int idx = (int) ((b.tsMs - start) / bucketMs);
            if (idx < 0 || idx >= points) {
                continue;
            }
            blockCounts[idx]++;
            txCounts[idx] += b.txs.size();
        }
        List<Map<String, Object>> pts = new ArrayList<>();
        for (int i = 0; i < points; i++) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("t", start + (long) i * bucketMs);
            p.put("blocks", blockCounts[i]);
            p.put("txs", txCounts[i]);
            pts.add(p);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("chain", chain);
        out.put("range", range);
        out.put("bucketMinutes", bucketMin);
        out.put("points", pts);
        return out;
    }

    /**
     * 区块详情：区块头 + 逐笔交易（ABI 解码 + 回执状态）
     */
    public Map<String, Object> blockDetail(String chain, long number) {
        Snapshot snap = snapshot(chain);
        if (snap == null) {
            return null;
        }
        AbstractChainClientProvider provider = providerOf(chain);
        Client client = provider == null ? null : provider.getClient();
        ChainDecoders cds = decoderOf(chain);
        for (BlockInfo b : snap.blocks) {
            if (b.number != number) {
                continue;
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("number", b.number);
            out.put("hash", b.hash);
            out.put("timestamp", b.tsMs);
            out.put("txCount", b.txs.size());
            List<Map<String, Object>> txs = new ArrayList<>();
            for (TxInfo t : b.txs) {
                Map<String, Object> tm = new LinkedHashMap<>();
                tm.put("hash", t.hash);
                tm.put("from", t.from);
                tm.put("to", t.to);
                AbiMethodDecoder.Decoded d = cds.forAddress(t.to).decode(t.input);
                if (d == null) {
                    tm.put("contract", null);
                    tm.put("method", fallbackMethodLabel(t));
                    tm.put("params", new ArrayList<>());
                } else {
                    tm.put("contract", d.contract);
                    tm.put("method", d.method);
                    tm.put("params", d.params);
                }
                tm.put("status", receiptStatus(client, t.hash));
                txs.add(tm);
            }
            out.put("transactions", txs);
            return out;
        }
        return null;
    }

    /**
     * 节点不可达/未启用时的提示信息
     */
    public String unavailableMessage(String chain) {
        AbstractChainClientProvider p = providerOf(chain);
        if (p == null) {
            return "未知的链: " + chain + "（可选 private / consortium）";
        }
        if (!p.isEnabled()) {
            return p.chainLabel() + "未启用";
        }
        return p.chainLabel() + "节点不可达: " + p.getPeers() + "，原因: " + p.getLastError();
    }

    // ---------- 内部实现 ----------

    private Map<String, Object> chainOverview(String chain) {
        AbstractChainClientProvider p = providerOf(chain);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", p.chainLabel());
        m.put("peers", p.getPeers());
        m.put("enabled", p.isEnabled());
        Snapshot snap = snapshot(chain);
        if (snap == null) {
            m.put("available", false);
            m.put("error", p.getLastError());
            return m;
        }
        m.put("available", true);
        m.put("height", snap.syncedUpTo);

        long todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long todayBlocks = 0;
        long todayTx = 0;
        for (BlockInfo b : snap.blocks) {
            if (b.tsMs >= todayStart) {
                todayBlocks++;
                todayTx += b.txs.size();
            }
        }
        m.put("todayBlocks", todayBlocks);
        m.put("todayTx", todayTx);
        m.put("avgBlockIntervalSec", avgBlockIntervalSec(snap));

        Client client = p.getClient();
        List<TxInfo> recent = recentTxs(snap, RECEIPT_SAMPLE);
        int ok = 0;
        int total = 0;
        for (TxInfo t : recent) {
            Integer st = receiptStatus(client, t.hash);
            if (st != null && st >= 0) {
                total++;
                if (st == 0) {
                    ok++;
                }
            }
        }
        m.put("txSuccessRate", total == 0 ? null : Math.round(ok * 1000.0 / total) / 10.0);
        m.put("txSampleCount", total);
        try {
            m.put("activeNodes", client.getGroupPeers().getGroupPeers().size());
        } catch (Exception e) {
            m.put("activeNodes", 0);
        }
        m.put("recentProductIds", recentProductIds(snap));
        return m;
    }

    /**
     * 增量同步区块快照；节点不可达时返回 null
     */
    private Snapshot snapshot(String chain) {
        AbstractChainClientProvider p = providerOf(chain);
        if (p == null || !p.isEnabled()) {
            return null;
        }
        Client client = p.getClient();
        if (client == null) {
            return null;
        }
        long height;
        try {
            height = client.getBlockNumber().getBlockNumber().longValue();
        } catch (Exception e) {
            log.warn("[dashboard] 获取 {} 区块高度失败: {}", chain, e.getMessage());
            return null;
        }
        Snapshot snap = snapshots.computeIfAbsent(chain, k -> new Snapshot());
        synchronized (snap) {
            if (snap.syncedUpTo >= height) {
                return snap;
            }
            long from = snap.syncedUpTo + 1;
            long lastSynced = snap.syncedUpTo;
            for (long n = from; n <= height; n++) {
                try {
                    BcosBlock bb = client.getBlockByNumber(BigInteger.valueOf(n), true);
                    BcosBlock.Block b = bb == null ? null : bb.getBlock();
                    if (b == null) {
                        continue;
                    }
                    BlockInfo bi = new BlockInfo();
                    bi.number = n;
                    bi.hash = b.getHash();
                    bi.tsMs = parseHexLong(b.getTimestamp());
                    if (b.getTransactions() != null) {
                        for (BcosBlock.TransactionResult tr : b.getTransactions()) {
                            TxInfo t = new TxInfo();
                            if (tr instanceof BcosBlock.TransactionObject) {
                                BcosBlock.TransactionObject obj = (BcosBlock.TransactionObject) tr;
                                t.hash = obj.getHash();
                                t.from = obj.getFrom();
                                t.to = obj.getTo();
                                t.input = obj.getInput();
                            } else {
                                t.hash = String.valueOf(tr.get());
                            }
                            bi.txs.add(t);
                        }
                    }
                    snap.blocks.add(bi);
                    lastSynced = n;
                } catch (Exception e) {
                    log.warn("[dashboard] 同步 {} 区块 #{} 失败: {}", chain, n, e.getMessage());
                    break;
                }
            }
            snap.syncedUpTo = lastSynced;
        }
        return snap;
    }

    private Double avgBlockIntervalSec(Snapshot snap) {
        List<Long> tsList = new ArrayList<>();
        for (BlockInfo b : snap.blocks) {
            if (b.tsMs > 0) {
                tsList.add(b.tsMs);
            }
        }
        int from = Math.max(0, tsList.size() - 100);
        if (tsList.size() - from < 2) {
            return null;
        }
        long sum = 0;
        int count = 0;
        for (int i = from + 1; i < tsList.size(); i++) {
            long diff = tsList.get(i) - tsList.get(i - 1);
            if (diff > 0 && diff < 3_600_000L) {
                sum += diff;
                count++;
            }
        }
        return count == 0 ? null : Math.round(sum / (double) count / 100.0) / 10.0;
    }

    private List<TxInfo> recentTxs(Snapshot snap, int limit) {
        List<TxInfo> out = new ArrayList<>();
        for (int i = snap.blocks.size() - 1; i >= 0 && out.size() < limit; i--) {
            for (int j = snap.blocks.get(i).txs.size() - 1; j >= 0 && out.size() < limit; j--) {
                out.add(snap.blocks.get(i).txs.get(j));
            }
        }
        return out;
    }

    /**
     * 从最近交易的解码参数里提取产品ID（SN-xx-xx 形态的字符串参数）
     */
    private List<String> recentProductIds(Snapshot snap) {
        List<String> out = new ArrayList<>();
        AbiMethodDecoder.Decoded d = null;
        ChainDecoders cds = null;
        int scanned = 0;
        for (int i = snap.blocks.size() - 1; i >= 0 && scanned < 60; i--) {
            for (TxInfo t : snap.blocks.get(i).txs) {
                scanned++;
                if (scanned > 60) {
                    break;
                }
                if (cds == null) {
                    cds = decoderOf(chainOfSnapshot(snap));
                }
                d = cds.forAddress(t.to).decode(t.input);
                if (d == null) {
                    continue;
                }
                for (Map<String, Object> p : d.params) {
                    String v = String.valueOf(p.get("value"));
                    if (v.startsWith("SN-") && !out.contains(v)) {
                        out.add(v);
                    }
                }
            }
        }
        return out.size() > 4 ? out.subList(0, 4) : out;
    }

    /**
     * 非业务合约交易的可读标签：合约部署、系统合约调用、WeCross 资源注册
     */
    private String fallbackMethodLabel(TxInfo t) {
        String to = t.to == null ? "" : t.to.toLowerCase();
        if ("0x0000000000000000000000000000000000000000".equals(to)) {
            return "合约部署";
        }
        if (to.matches("0x0{36}10[0-9a-f]{2}")) {
            return "系统合约调用";
        }
        String input = t.input == null ? "" : t.input.toLowerCase();
        if (input.startsWith("0xaa7fb5a0")) {
            return "WeCross 资源注册";
        }
        return "未识别合约调用";
    }

    private String chainOfSnapshot(Snapshot snap) {
        for (Map.Entry<String, Snapshot> e : snapshots.entrySet()) {
            if (e.getValue() == snap) {
                return e.getKey();
            }
        }
        return "private";
    }

    private Integer receiptStatus(Client client, String txHash) {
        if (client == null || txHash == null || txHash.isEmpty()) {
            return null;
        }
        Integer cached = receiptStatusCache.get(txHash);
        if (cached != null) {
            return cached;
        }
        int status = -1;
        try {
            BcosTransactionReceipt r = client.getTransactionReceipt(txHash);
            Optional<TransactionReceipt> o = r == null ? Optional.empty() : r.getTransactionReceipt();
            if (o.isPresent() && o.get().getStatus() != null) {
                status = Integer.decode(o.get().getStatus());
            }
        } catch (Exception e) {
            status = -1;
        }
        receiptStatusCache.put(txHash, status);
        return status;
    }

    private ChainDecoders decoderOf(String chain) {
        return decoders.computeIfAbsent(chain, k -> {
            ChainDecoders cd = new ChainDecoders();
            ChainSetting setting = "consortium".equals(k)
                    ? chainProperties.getConsortiumChain() : chainProperties.getPrivateChain();
            String dir = "consortium".equals(k) ? "consortium-chain" : "private-chain";
            for (Map.Entry<String, String> e : setting.getContract().entrySet()) {
                String pascal = kebabToPascal(e.getKey());
                String abi = ChainResourceUtil.read("chain/" + dir + "/abi/" + pascal + ".abi");
                AbiMethodDecoder single = new AbiMethodDecoder();
                single.addAbi(pascal, abi);
                cd.merged.addAbi(pascal, abi);
                if (e.getValue() != null) {
                    cd.byAddress.put(e.getValue().toLowerCase(), single);
                }
            }
            return cd;
        });
    }

    private String kebabToPascal(String kebab) {
        StringBuilder sb = new StringBuilder();
        for (String part : kebab.split("-")) {
            if (part.isEmpty()) {
                continue;
            }
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    private long parseHexLong(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0;
        }
        try {
            String s = hex.startsWith("0x") ? hex.substring(2) : hex;
            return Long.parseUnsignedLong(s, 16);
        } catch (Exception e) {
            return 0;
        }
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
}
