package com.trademall.trade.interfaces.rest;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.trade.dto.AdminOverviewDTO;
import com.trademall.common.Result;
import com.trademall.trade.application.TradeOpsAppService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 交易域管理端（网关路由 /api/admin/{overview,outbox/**,chaos/status,chaos/reset,chaos/trade}）
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class TradeAdminController {

    private final TradeOpsAppService tradeOpsAppService;

    @GetMapping("/overview")
    public Result<AdminOverviewDTO> overview() {
        return Result.ok(tradeOpsAppService.overview());
    }

    @GetMapping("/outbox/dead")
    public Result<List<DeadMessageDTO>> deadOutbox() {
        return Result.ok(tradeOpsAppService.listDeadOutbox());
    }

    @PostMapping("/outbox/{id}/requeue")
    public Result<Void> requeue(@PathVariable Long id) {
        tradeOpsAppService.requeueOutbox(id);
        return Result.ok();
    }

    @GetMapping("/chaos/status")
    public Result<ChaosStatusDTO> chaosStatus() {
        return Result.ok(tradeOpsAppService.chaosStatus());
    }

    @PostMapping("/chaos/reset")
    public Result<Void> chaosReset() {
        tradeOpsAppService.resetChaos();
        return Result.ok();
    }

    /** 测试专用开关：G1 回滚演练（库存预扣后注入失败） */
    @PostMapping("/chaos/trade")
    public Result<Void> tradeChaos(@RequestBody Map<String, Object> body) {
        boolean fail = Boolean.parseBoolean(String.valueOf(body.getOrDefault("createFailAfterReserve", false)));
        tradeOpsAppService.setTradeChaos(fail);
        return Result.ok();
    }
}
