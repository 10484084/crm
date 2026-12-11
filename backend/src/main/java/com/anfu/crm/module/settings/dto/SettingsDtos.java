package com.anfu.crm.module.settings.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

public final class SettingsDtos {

    public record CompanySettings(@NotBlank(message = "公司名称不能为空") String name,
                                  @NotBlank(message = "联系电话不能为空") String phone,
                                  String address) {
    }

    public record PushSettings(String webhook, String pushTime, boolean enabled, boolean personal,
                               String scope, List<Long> ownerIds, PushResult lastResult) {
    }

    public record SavePushRequest(String webhook, String pushTime, boolean enabled, boolean personal,
                                  String scope, List<Long> ownerIds) {
    }

    public record PushResult(boolean success, String message, LocalDateTime pushedAt, int recipientCount) {
    }

    public record SettingsView(CompanySettings company, PushSettings push) {
    }
}
