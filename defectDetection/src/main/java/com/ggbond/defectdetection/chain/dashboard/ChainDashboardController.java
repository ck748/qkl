package com.ggbond.defectdetection.chain.dashboard;

import com.ggbond.defectdetection.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 链上产数大屏接口：全部数据来自双链节点真实查询，节点不可达时返回明确错误而不是假数据。
 */
@RestController
@RequestMapping({"/api/chain/dashboard", "/chain/dashboard"})
@Slf4j
public class ChainDashboardController {

    @Autowired
    private ChainDashboardService dashboardService;

    /**
     * 大屏总览：双链高度、今日上链、平均出块、交易成功率、活跃节点、最近产品ID
     */
    @GetMapping("/overview")
    public Result overview() {
        return Result.success("获取大屏总览成功", dashboardService.overview());
    }

    /**
     * 最近区块列表（新区块在前）
     *
     * @param chain private 或 consortium
     * @param limit 返回条数，默认 5
     */
    @GetMapping("/blocks")
    public Result blocks(@RequestParam(defaultValue = "private") String chain,
                         @RequestParam(defaultValue = "5") int limit) {
        List<Map<String, Object>> list = dashboardService.recentBlocks(chain, Math.min(Math.max(limit, 1), 20));
        if (list == null) {
            return Result.fail(dashboardService.unavailableMessage(chain));
        }
        return Result.success("获取最近区块成功", list);
    }

    /**
     * 上链趋势：按时间桶统计真实区块数与交易数
     *
     * @param range 1h / 24h / 7d / 30d
     */
    @GetMapping("/trend")
    public Result trend(@RequestParam(defaultValue = "private") String chain,
                        @RequestParam(defaultValue = "1h") String range) {
        Map<String, Object> data = dashboardService.trend(chain, range);
        if (data == null) {
            return Result.fail(dashboardService.unavailableMessage(chain));
        }
        return Result.success("获取上链趋势成功", data);
    }

    /**
     * 区块详情：区块头 + 逐笔交易（ABI 解码参数 + 回执状态）
     */
    @GetMapping("/block")
    public Result block(@RequestParam(defaultValue = "private") String chain,
                        @RequestParam long number) {
        Map<String, Object> data = dashboardService.blockDetail(chain, number);
        if (data == null) {
            return Result.fail(dashboardService.unavailableMessage(chain));
        }
        return Result.success("获取区块详情成功", data);
    }
}
