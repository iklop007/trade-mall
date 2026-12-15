package com.trademall.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * SPA 路由回退：前端 history 模式下刷新/直达深链时，
 * 把页面路由转发到 index.html 交给 Vue Router 处理。
 * （仅覆盖前端已注册的路由，API 前缀 /api 不受影响）
 */
@Controller
public class SpaFallbackController {

    @GetMapping({"/orders", "/cart", "/coupon", "/checkout", "/seckill", "/refund", "/admin"})
    public String flatRoutes() {
        return "forward:/index.html";
    }

    @GetMapping({"/product/{id}", "/order/{orderNo}", "/pay/{payNo}"})
    public String paramRoutes() {
        return "forward:/index.html";
    }
}
