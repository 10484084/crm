package com.anfu.crm.module.contract.dto;

import com.anfu.crm.module.quote.dto.QuoteDtos.Amounts;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ContractDtos {
    public record CreateRequest(
            @NotNull(message = "请选择客户") Long customerId,
            @NotBlank(message = "请填写签约人姓名") String signerName,
            @NotBlank(message = "请填写身份证号码") String signerIdCard,
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号需为 11 位") String signerPhone,
            @NotBlank(message = "请填写地址") String signerAddress,
            @NotBlank @Pattern(regexp = "定金|全款|暂不约定", message = "收款类型不正确") String payType,
            @DecimalMin(value = "0", message = "收款金额不能为负") BigDecimal payAmount
    ) {}

    public record ItemView(Long id, String productName, String brand, String model, String mode,
                           String unit, Integer qty, BigDecimal salePrice, BigDecimal costPrice,
                           BigDecimal lineAmount) {}

    public record SignatureView(String role, String signatureUrl, String ip, LocalDateTime signedAt) {}

    public record ContractView(
            Long id, String contractNo, Long ownerId, String ownerName, Long customerId, Long quoteId,
            String quoteNo, String customerName, String status, BigDecimal totalAmount,
            String signerName, String signerIdCardMasked, String signerPhone, String signerAddress,
            String payType, BigDecimal payAmount, LocalDateTime clientSignedAt, LocalDateTime salesSignedAt,
            LocalDateTime voidedAt, String voidedByName, String voidReason, LocalDateTime createdAt,
            Amounts amounts, List<ItemView> items, List<SignatureView> signatures
    ) {}

    public record SignLinkResponse(String contractNo, String code) {}

    public record SignatureRequest(@NotBlank(message = "请先手写签名") String signatureData) {}

    public record PublicSignRequest(
            @NotBlank String contractNo,
            @NotBlank String code,
            @NotBlank(message = "请先手写签名") String signatureData
    ) {}

    public record VoidRequest(
            @NotBlank(message = "请选择作废原因") String reason,
            String memo
    ) {}

    public record PublicItemView(String productName, String brand, String model, String mode,
                                 String unit, Integer qty, BigDecimal salePrice, BigDecimal lineAmount) {}

    public record PublicAmounts(BigDecimal goodsAmount, BigDecimal vasMeAmount, BigDecimal vasSelfAmount,
                                BigDecimal discountAmount, BigDecimal totalAmount) {}

    public record PublicContractView(
            String contractNo, String customerName, String status, BigDecimal totalAmount,
            String signerName, String signerIdCard, String signerPhone, String signerAddress,
            String payType, BigDecimal payAmount, LocalDateTime createdAt,
            PublicAmounts amounts, List<PublicItemView> items,
            String companyName, String companyPhone, String companyAddress
    ) {}

    public record SignResult(String contractNo, String status, String message) {}
}
