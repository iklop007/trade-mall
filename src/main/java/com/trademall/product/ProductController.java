package com.trademall.product;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Result;
import com.trademall.product.entity.Category;
import com.trademall.product.entity.Product;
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

    private final ProductService productService;

    @GetMapping("/category/list")
    public Result<List<Category>> categories() {
        return Result.ok(productService.listCategories());
    }

    @GetMapping("/list")
    public Result<Page<Product>> list(@RequestParam(required = false) Long categoryId,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(productService.listProducts(categoryId, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.ok(productService.getProduct(id));
    }
}
