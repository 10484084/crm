package com.anfu.crm.module.contract.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("contract_sign_record")
public class ContractSignRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long contractId;
    private String role;
    private String signatureUrl;
    private String ip;
    private String userAgent;
    private LocalDateTime signedAt;
}
