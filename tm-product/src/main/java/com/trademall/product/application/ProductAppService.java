package com.trademall.product.application;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.api.product.dto.SkuDTO;
import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.product.domain.Category;
import com.trademall.product.domain.Product;
import com.trademall.product.domain.ProductRepository;
import com.trademall.product.infrastructure.rpc.InventoryClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProductAppService {

    private final ProductRepository productRepository;
    private final InventoryClient inventoryClient;

    public List<Category> listCategories() {
        return productRepository.listCategories();
    }

    public Page<Product> listProducts(Long categoryId, String keyword, int page, int size) {
        Page<Product> result = productRepository.pageOnSale(categoryId, keyword, page, size);
        fillAvailableStock(result.getRecords());
        return result;
    }

    public Product getProduct(Long id) {
        Product product = productRepository.findById(id);
        if (product == null || product.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
        }
        fillAvailableStock(List.of(product));
        return product;
    }

    /** 下单校验：不存在/下架 → BizException */
    public SkuDTO getOnSaleSku(Long productId) {
        Product p = productRepository.findById(productId);
        if (p == null || p.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
        }
        return toSku(p);
    }

    public List<SkuDTO> listSkus(Collection<Long> productIds) {
        return productRepository.findByIds(productIds).stream().map(this::toSku).toList();
    }

    /** 批量填充可售库存（一次 RPC 一批，失败降级 0） */
    private void fillAvailableStock(List<Product> products) {
        if (products.isEmpty()) {
            return;
        }
        Map<Long, Integer> stockMap = inventoryClient.getAvailableBatch(
                products.stream().map(Product::getId).distinct().toList());
        products.forEach(p -> p.setAvailableStock(stockMap.getOrDefault(p.getId(), 0)));
    }

    private SkuDTO toSku(Product p) {
        SkuDTO dto = new SkuDTO();
        dto.setId(p.getId());
        dto.setTitle(p.getTitle());
        dto.setSubtitle(p.getSubtitle());
        dto.setMainImage(p.getMainImage());
        dto.setPrice(p.getPrice());
        dto.setOriginalPrice(p.getOriginalPrice());
        dto.setCategoryId(p.getCategoryId());
        dto.setStatus(p.getStatus());
        dto.setSales(p.getSales());
        return dto;
    }
}
