package com.trademall.trade.interfaces.rest;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Result;
import com.trademall.common.web.UserContext;
import com.trademall.common.web.limiter.RateLimit;
import com.trademall.trade.application.OrderAppService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderAppService orderAppService;

    /** 获取防重 token（进入结算页时调用） */
    @GetMapping("/token")
    public Result<String> token() {
        return Result.ok(orderAppService.createToken(UserContext.getUserId()));
    }

    /** 创建订单（限流 + 幂等 + 防重） */
    @PostMapping("/create")
    @RateLimit(key = "order:create", limit = 30, windowSeconds = 1)
    public Result<String> create(@RequestBody OrderAppService.OrderCreateRequest request) {
        return Result.ok(orderAppService.createOrder(UserContext.getUserId(), request));
    }

    /** 订单分页 */
    @GetMapping("/page")
    public Result<Page<OrderAppService.OrderVO>> page(@RequestParam(required = false) Integer status,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(orderAppService.pageOrders(UserContext.getUserId(), status, page, size));
    }

    /** 订单详情 */
    @GetMapping("/{orderNo}")
    public Result<OrderAppService.OrderVO> detail(@PathVariable String orderNo) {
        return Result.ok(orderAppService.getDetail(UserContext.getUserId(), orderNo));
    }

    /** 取消订单 */
    @PostMapping("/cancel/{orderNo}")
    public Result<Void> cancel(@PathVariable String orderNo) {
        orderAppService.cancelOrder(UserContext.getUserId(), orderNo);
        return Result.ok();
    }
}
