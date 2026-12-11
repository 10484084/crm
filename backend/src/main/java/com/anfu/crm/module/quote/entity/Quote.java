package com.anfu.crm.module.quote.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("quote")
public class Quote {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String quoteNo;
    private Long ownerId;
    private Long customerId;
    private String customerName;
    private String status;
    private BigDecimal goodsAmount;
    private BigDecimal vasMeAmount;
    private BigDecimal vasSelfAmount;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private BigDecimal costAmount;
    private BigDecimal profitAmount;
    private String remark;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
    private Long updatedBy;
}
