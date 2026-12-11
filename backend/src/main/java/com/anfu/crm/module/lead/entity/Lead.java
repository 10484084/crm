package com.anfu.crm.module.lead.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lead")
public class Lead {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String creditCode;
    private String contact;
    private String phone;
    private String province;
    private String city;
    private String district;
    private String address;
    private String rawAddress;
    private String source;
    private String status;
    private Long importBatchId;
    private Long claimedBy;
    private LocalDateTime claimedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
