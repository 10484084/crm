package com.anfu.crm.module.log.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("operation_log")
public class OperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long actorId;
    private String actorName;
    private String actorType;
    private String type;
    private String target;
    private String detail;
    private String ip;
    private Boolean archived;
    private LocalDateTime createdAt;
}
