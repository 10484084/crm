package com.anfu.crm.module.quote.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("quote_item")
public class QuoteItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quoteId;
    private Long productId;
    private String productName;
    private String brand;
    private String model;
    private String mode;
    private String unit;
    private Integer qty;
    private BigDecimal salePrice;
    private BigDecimal costPrice;
    private BigDecimal lineAmount;
}
