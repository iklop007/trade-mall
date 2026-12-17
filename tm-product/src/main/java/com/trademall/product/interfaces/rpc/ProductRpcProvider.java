package com.trademall.product.interfaces.rpc;

import com.trademall.api.product.ProductRpcService;
import com.trademall.api.product.dto.SkuDTO;
import com.trademall.common.BizException;
import com.trademall.product.application.ProductAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.Collection;
import java.util.List;

@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class ProductRpcProvider implements ProductRpcService {

    private final ProductAppService productAppService;

    @Override
    public SkuDTO getOnSaleSku(Long productId) throws BizException {
        return productAppService.getOnSaleSku(productId);
    }

    @Override
    public List<SkuDTO> listSkus(Collection<Long> productIds) {
        return productAppService.listSkus(productIds);
    }
}
