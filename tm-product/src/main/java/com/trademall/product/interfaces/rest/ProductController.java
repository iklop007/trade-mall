package com.trademall.product.interfaces.rest;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Result;
import com.trademall.product.application.ProductAppService;
import com.trademall.product.domain.Category;
import com.trademall.product.domain.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductAppService productAppService;

    @GetMapping("/category/list")
    public Result<List<Category>> categories() {
        return Result.ok(productAppService.listCategories());
    }

    @GetMapping("/list")
    public Result<Page<Product>> list(@RequestParam(required = false) Long categoryId,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(productAppService.listProducts(categoryId, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.ok(productAppService.getProduct(id));
    }
}
