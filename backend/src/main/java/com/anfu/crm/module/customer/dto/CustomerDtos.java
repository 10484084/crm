package com.anfu.crm.module.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CustomerDtos {

    public record CustomerView(
            Long id,
            Long ownerId,
            String ownerName,
            String name,
            String contact,
            String phone,
            String province,
            String city,
            String district,
            String address,
            BigDecimal lat,
            BigDecimal lng,
            String source,
            String status,
            String summary,
            LocalDateTime nextFollowAt,
            LocalDateTime createdAt,
            boolean located
    ) {
    }

    public record FollowView(
            Long id,
            String content,
            Long operatorId,
            String operatorName,
            LocalDateTime createdAt
    ) {
    }

    public record RelatedTodo(Long id, String title, boolean done, LocalDateTime dueAt) {
    }

    public record QuoteBrief(Long id, String quoteNo, String status, BigDecimal totalAmount, Integer itemCount) {
    }

    public record ContractBrief(Long id, String contractNo, String status, BigDecimal totalAmount, LocalDateTime createdAt) {
    }

    public record CustomerDetail(
            CustomerView customer,
            List<FollowView> follows,
            List<RelatedTodo> todos,
            List<QuoteBrief> quotes,
            List<ContractBrief> contracts
    ) {
    }

    public record CustomerCounts(long all, long following, long pendingSign, long signed, long abandoned) {
    }

    public record CustomerListResult(
            List<CustomerView> list,
            long total,
            long page,
            long size,
            CustomerCounts counts
    ) {
    }

    public record CreateCustomerRequest(
            @NotBlank(message = "请输入门店名称") String name,
            String contact,
            String phone,
            String province,
            String city,
            String district,
            String address,
            String source,
            String summary,
            BigDecimal lat,
            BigDecimal lng,
            Boolean confirmDuplicate
    ) {
    }

    public record FollowRequest(
            @NotBlank(message = "请输入跟进内容") String content,
            LocalDateTime nextFollowAt
    ) {
    }

    public record AbandonRequest(@NotBlank(message = "请选择放弃原因") String reason) {
    }

    public record ReassignRequest(@NotNull(message = "请选择新归属业务员") Long ownerId) {
    }
}
