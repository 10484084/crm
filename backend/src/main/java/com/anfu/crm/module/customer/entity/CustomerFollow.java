package com.anfu.crm.module.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer_follow")
public class CustomerFollow {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String content;
    private Long operatorId;
    private LocalDateTime createdAt;
}
