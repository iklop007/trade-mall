package com.trademall.cart.interfaces.rest;

import com.trademall.cart.application.CartAppService;
import com.trademall.common.Result;
import com.trademall.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartAppService cartAppService;

    @GetMapping("/list")
    public Result<List<CartAppService.CartItemVO>> list() {
        return Result.ok(cartAppService.list(UserContext.getUserId()));
    }

    @PostMapping("/add")
    public Result<Void> add(@RequestBody Map<String, Object> body) {
        Long productId = Long.valueOf(body.get("productId").toString());
        Integer quantity = body.get("quantity") == null ? 1 : Integer.valueOf(body.get("quantity").toString());
        cartAppService.add(UserContext.getUserId(), productId, quantity);
        return Result.ok();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long userId = UserContext.getUserId();
        if (body.containsKey("quantity")) {
            cartAppService.updateQuantity(userId, id, Integer.valueOf(body.get("quantity").toString()));
        }
        if (body.containsKey("checked")) {
            cartAppService.updateChecked(userId, id, Integer.valueOf(body.get("checked").toString()));
        }
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        cartAppService.remove(UserContext.getUserId(), id);
        return Result.ok();
    }
}
