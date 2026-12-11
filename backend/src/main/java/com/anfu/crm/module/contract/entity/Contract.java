package com.anfu.crm.module.contract.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("contract")
public class Contract {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String contractNo;
    private Long ownerId;
    private Long customerId;
    private Long quoteId;
    private String customerName;
    private BigDecimal totalAmount;
    private String status;
    private String signerName;
    private String signerIdCardCipher;
    private String signerPhone;
    private String signerAddress;
    private String payType;
    private BigDecimal payAmount;
    private String signCodeHash;
    private LocalDateTime clientSignedAt;
    private LocalDateTime salesSignedAt;
    private LocalDateTime voidedAt;
    private Long voidedBy;
    private String voidReason;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
