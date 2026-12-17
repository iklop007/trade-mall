package com.trademall.api.inventory.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class StockDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long productId;
    private Integer totalStock;
    private Integer availableStock;
    private Integer lockedStock;
}
