package com.anfu.crm.module.contract.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("contract_item")
public class ContractItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long contractId;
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
