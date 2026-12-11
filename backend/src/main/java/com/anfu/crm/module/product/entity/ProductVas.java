package com.anfu.crm.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("product_vas")
public class ProductVas {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private String name;
    private String payer;
    private String billing;
    private BigDecimal price;
    private Integer sort;
}
