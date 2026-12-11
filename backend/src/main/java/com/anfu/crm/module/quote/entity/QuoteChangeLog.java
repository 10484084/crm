package com.anfu.crm.module.quote.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("quote_change_log")
public class QuoteChangeLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quoteId;
    private BigDecimal oldTotal;
    private BigDecimal newTotal;
    private Long operatorId;
    private LocalDateTime createdAt;
}
