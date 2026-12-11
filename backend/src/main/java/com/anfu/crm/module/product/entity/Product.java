package com.anfu.crm.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long groupId;
    private String name;
    private String brandCn;
    private String brandEn;
    private String model;
    private String tag;
    private String mode;
    private String unit;
    private BigDecimal cost;
    private BigDecimal price;
    private BigDecimal channelPrice;
    private String status;
    private String imageUrl;
    private String remark;
    private Integer sort;
    @TableLogic
    private Boolean deleted;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
