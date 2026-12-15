package com.trademall.order;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Result;
import com.trademall.common.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /** 获取防重 token（进入结算页时调用） */
    @GetMapping("/token")
    public Result<String> token() {
        return Result.ok(orderService.createToken(UserContext.getUserId()));
    }

    /** 创建订单（限流 + 幂等 + 防重） */
    @PostMapping("/create")
    @com.trademall.limiter.RateLimit(key = "order:create", limit = 30, windowSeconds = 1)
    public Result<String> create(@RequestBody OrderService.OrderCreateRequest request) {
        return Result.ok(orderService.createOrder(UserContext.getUserId(), request));
    }

    /** 订单分页 */
    @GetMapping("/page")
    public Result<Page<OrderService.OrderVO>> page(@RequestParam(required = false) Integer status,
                                                   @RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "10") int size) {
        return Result.ok(orderService.pageOrders(UserContext.getUserId(), status, page, size));
    }

    /** 订单详情 */
    @GetMapping("/{orderNo}")
    public Result<OrderService.OrderVO> detail(@PathVariable String orderNo) {
        return Result.ok(orderService.getDetail(UserContext.getUserId(), orderNo));
    }

    /** 取消订单 */
    @PostMapping("/cancel/{orderNo}")
    public Result<Void> cancel(@PathVariable String orderNo) {
        orderService.cancelOrder(UserContext.getUserId(), orderNo);
        return Result.ok();
    }
}
