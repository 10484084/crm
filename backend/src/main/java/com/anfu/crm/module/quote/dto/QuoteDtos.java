package com.anfu.crm.module.quote.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class QuoteDtos {
    public record ItemRequest(
            @NotNull Long productId,
            @NotNull @Min(value = 1, message = "商品数量至少为 1") Integer qty,
            @NotNull @DecimalMin(value = "0", message = "售价不能小于 0") BigDecimal salePrice,
            List<Long> vasIds
    ) {}

    public record SaveQuoteRequest(
            @NotNull(message = "请先选择报价客户") Long customerId,
            @NotNull @DecimalMin(value = "0", message = "优惠金额不能为负数") BigDecimal discountAmount,
            @NotEmpty(message = "先选至少一个商品") List<@Valid ItemRequest> items,
            String remark
    ) {}

    public record Amounts(
            BigDecimal goodsAmount,
            BigDecimal vasMeAmount,
            BigDecimal vasSelfAmount,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            BigDecimal costAmount,
            BigDecimal profitAmount
    ) {}

    public record VasView(Long id, Long sourceVasId, String name, String payer, String billing,
                          BigDecimal price, Integer qty, BigDecimal amount) {}

    public record ItemView(Long id, Long productId, String productName, String brand, String model,
                           String mode, String unit, Integer qty, BigDecimal salePrice,
                           BigDecimal costPrice, BigDecimal lineAmount, List<VasView> vas) {}

    public record ChangeView(Long id, BigDecimal oldTotal, BigDecimal newTotal,
                             String operatorName, LocalDateTime createdAt) {}

    public record QuoteView(
            Long id, String quoteNo, Long ownerId, String ownerName, Long customerId,
            String customerName, String status, BigDecimal goodsAmount, BigDecimal vasMeAmount,
            BigDecimal vasSelfAmount, BigDecimal discountAmount, BigDecimal totalAmount,
            BigDecimal costAmount, BigDecimal profitAmount, String remark, Integer version,
            LocalDateTime createdAt, LocalDateTime updatedAt, Integer itemCount,
            List<ItemView> items, List<ChangeView> changes
    ) {}
}
