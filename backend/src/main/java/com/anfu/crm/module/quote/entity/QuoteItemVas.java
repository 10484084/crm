package com.anfu.crm.module.quote.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("quote_item_vas")
public class QuoteItemVas {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quoteItemId;
    private String name;
    private String payer;
    private String billing;
    private BigDecimal price;
    private Integer qty;
}
