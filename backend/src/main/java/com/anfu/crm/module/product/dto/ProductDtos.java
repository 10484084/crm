package com.anfu.crm.module.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.List;

public final class ProductDtos {

    public record GroupView(Long id, String name, Integer sort, long productCount) {
    }

    public record SaveGroupRequest(
            @NotBlank(message = "请输入分组名称") String name,
            Integer sort
    ) {
    }

    public record VasView(Long id, String name, String payer, String billing, BigDecimal price, Integer sort) {
    }

    public record SpecView(Long id, String name, String specValue, Integer sort) {
    }

    public record ProductView(
            Long id,
            Long groupId,
            String groupName,
            String name,
            String brandCn,
            String brandEn,
            String model,
            String tag,
            String mode,
            String unit,
            BigDecimal cost,
            BigDecimal price,
            BigDecimal channelPrice,
            String status,
            String imageUrl,
            String remark,
            Integer sort,
            List<VasView> vas,
            List<SpecView> specs
    ) {
    }

    public record VasRequest(
            @NotBlank(message = "请输入增值服务名称") String name,
            String payer,
            String billing,
            @NotNull(message = "请输入参考价")
            @DecimalMin(value = "0", message = "参考价不能为负数") BigDecimal price
    ) {
    }

    public record SpecRequest(
            @NotBlank(message = "请输入参数名") String name,
            String specValue
    ) {
    }

    public record SaveProductRequest(
            @NotNull(message = "请选择商品分组") Long groupId,
            @NotBlank(message = "请输入商品名称") String name,
            String brandCn,
            String brandEn,
            String model,
            String tag,
            String mode,
            String unit,
            @DecimalMin(value = "0", message = "成本价不能为负数") BigDecimal cost,
            @NotNull(message = "请输入零售价")
            @DecimalMin(value = "0.01", message = "零售价必须大于 0") BigDecimal price,
            BigDecimal channelPrice,
            String status,
            String imageUrl,
            String remark,
            Integer sort,
            @Valid List<VasRequest> vas,
            @Valid List<SpecRequest> specs
    ) {
    }

    public record PriceRequest(
            @NotNull(message = "请输入成本价")
            @DecimalMin(value = "0", message = "成本价不能为负数") BigDecimal cost,
            @NotNull(message = "请输入零售价")
            @DecimalMin(value = "0.01", message = "零售价必须大于 0") BigDecimal price
    ) {
    }

    public record StatusRequest(
            @NotBlank(message = "请选择售卖状态")
            @Pattern(regexp = "ENABLED|DISABLED", message = "售卖状态不正确") String status
    ) {
    }

    public record SortRequest(@NotNull List<Long> ids) {
    }
}
