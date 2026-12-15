package com.trademall.product;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.product.entity.Category;
import com.trademall.product.entity.Product;
import com.trademall.product.mapper.CategoryMapper;
import com.trademall.product.mapper.ProductMapper;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final StockService stockService;

    public List<Category> listCategories() {
        return categoryMapper.selectList(new QueryWrapper<Category>().orderByAsc("sort"));
    }

    public Page<Product> listProducts(Long categoryId, String keyword, int page, int size) {
        QueryWrapper<Product> qw = new QueryWrapper<>();
        qw.eq("status", 1);
        if (categoryId != null) {
            qw.eq("category_id", categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("title", keyword).or().like("subtitle", keyword));
        }
        qw.orderByDesc("sales");
        Page<Product> result = productMapper.selectPage(new Page<>(page, size), qw);
        // 填充可售库存
        result.getRecords().forEach(p -> p.setAvailableStock(stockService.getAvailable(p.getId())));
        return result;
    }

    public Product getProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null || product.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
        }
        product.setAvailableStock(stockService.getAvailable(id));
        return product;
    }
}
