package com.trademall.product.domain;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.Collection;
import java.util.List;

public interface ProductRepository {

    List<Category> listCategories();

    Page<Product> pageOnSale(Long categoryId, String keyword, int page, int size);

    Product findById(Long id);

    List<Product> findByIds(Collection<Long> ids);
}
