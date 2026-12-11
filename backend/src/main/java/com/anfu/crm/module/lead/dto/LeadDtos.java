package com.anfu.crm.module.lead.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class LeadDtos {

    public record LeadView(
            Long id,
            String name,
            String creditCode,
            String contact,
            String phone,
            String province,
            String city,
            String district,
            String address,
            String rawAddress,
            String status,
            LocalDateTime createdAt
    ) {
    }

    public record AssignRequest(@NotNull(message = "请选择业务员") Long salesId) {
    }

    public record BatchAssignRequest(
            @NotEmpty(message = "请先勾选要分配的线索") List<Long> ids,
            @NotNull(message = "请选择业务员") Long salesId
    ) {
    }

    public record ImportRow(
            String name,
            String creditCode,
            String contact,
            String rawAddress,
            String province,
            String city,
            String district,
            String address
    ) {
    }

    public record DuplicateSample(String name, String creditCode, String reason) {
    }

    public record InvalidSample(int rowNumber, String name, String reason) {
    }

    public record PreviewPayload(
            int total,
            List<ImportRow> rows,
            List<DuplicateSample> duplicates,
            List<InvalidSample> invalids
    ) {
    }

    public record PreviewResponse(
            Long batchId,
            int total,
            int importable,
            int duplicates,
            int invalid,
            Map<String, Long> districtCounts,
            List<DuplicateSample> duplicateSamples,
            List<InvalidSample> invalidSamples,
            List<ImportRow> samples
    ) {
    }
}
