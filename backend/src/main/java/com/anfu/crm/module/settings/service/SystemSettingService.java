package com.anfu.crm.module.settings.service;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.module.settings.dto.SettingsDtos.CompanySettings;
import com.anfu.crm.module.settings.dto.SettingsDtos.PushResult;
import com.anfu.crm.module.settings.dto.SettingsDtos.PushSettings;
import com.anfu.crm.module.settings.dto.SettingsDtos.SavePushRequest;
import com.anfu.crm.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SystemSettingService {

    public static final String WEBHOOK_PREFIX = "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=";
    private final JdbcTemplate jdbcTemplate;

    public CompanySettings company() {
        Map<String, String> values = values();
        return new CompanySettings(
                values.getOrDefault("company.name", "淄博安付信息技术有限公司"),
                values.getOrDefault("company.phone", "18653302264"),
                values.getOrDefault("company.address", "山东省淄博市桓台县天齐创新创业中心16栋123室"));
    }

    @Transactional
    public CompanySettings saveCompany(CompanySettings request) {
        if (!StringUtils.hasText(request.name()) || !StringUtils.hasText(request.phone())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "公司名称和联系电话不能为空");
        }
        if (!request.phone().trim().matches("^(1\\d{10}|0\\d{2,3}-?\\d{7,8})$")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入正确的手机号或座机号");
        }
        set("company.name", request.name().trim());
        set("company.phone", request.phone().trim());
        set("company.address", request.address() == null ? "" : request.address().trim());
        return company();
    }

    public PushSettings push() {
        Map<String, String> values = values();
        List<Long> ownerIds = Arrays.stream(values.getOrDefault("push.owner_ids", "").split(","))
                .filter(StringUtils::hasText).map(Long::valueOf).toList();
        return new PushSettings(values.getOrDefault("push.webhook", ""),
                values.getOrDefault("push.time", "08:30"),
                Boolean.parseBoolean(values.getOrDefault("push.enabled", "false")),
                Boolean.parseBoolean(values.getOrDefault("push.personal", "false")),
                values.getOrDefault("push.scope", "ALL"), ownerIds, lastResult());
    }

    @Transactional
    public PushSettings savePush(SavePushRequest request) {
        String webhook = request.webhook() == null ? "" : request.webhook().trim();
        String pushTime = request.pushTime() == null ? "" : request.pushTime().trim();
        String scope = StringUtils.hasText(request.scope()) ? request.scope() : "ALL";
        if (!pushTime.matches("^([01]\\d|2[0-3]):[0-5]\\d$")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "推送时间格式必须为 HH:mm");
        }
        if (request.enabled() && !StringUtils.hasText(webhook)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "启用推送时 Webhook 不能为空");
        }
        if (StringUtils.hasText(webhook) && !webhook.startsWith(WEBHOOK_PREFIX)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入正确的企业微信群机器人 Webhook 地址");
        }
        List<Long> ownerIds = request.ownerIds() == null ? List.of() : request.ownerIds().stream().distinct().toList();
        if (!List.of("ALL", "SELECTED").contains(scope)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择正确的推送范围");
        }
        if ("SELECTED".equals(scope) && ownerIds.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "指定业务员推送时至少选择一人");
        }
        set("push.webhook", webhook);
        set("push.time", pushTime);
        set("push.enabled", String.valueOf(request.enabled()));
        set("push.personal", String.valueOf(request.personal()));
        set("push.scope", scope);
        set("push.owner_ids", ownerIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        return push();
    }

    public void markScheduledPush(String date) {
        set("push.last_scheduled_date", date);
    }

    public String lastScheduledPushDate() {
        return values().getOrDefault("push.last_scheduled_date", "");
    }

    public PushResult lastResult() {
        return jdbcTemplate.query("SELECT success, message, recipient_count, pushed_at FROM todo_push_log ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? new PushResult(rs.getBoolean("success"), rs.getString("message"),
                        rs.getTimestamp("pushed_at").toLocalDateTime(), rs.getInt("recipient_count")) : null);
    }

    private Map<String, String> values() {
        return jdbcTemplate.query("SELECT setting_key, setting_value FROM system_setting", rs -> {
            Map<String, String> result = new java.util.HashMap<>();
            while (rs.next()) {
                result.put(rs.getString("setting_key"), rs.getString("setting_value"));
            }
            return result;
        });
    }

    private void set(String key, String value) {
        Long userId = SecurityUtils.currentUserIdOrNull();
        int updated = jdbcTemplate.update(
                "UPDATE system_setting SET setting_value = ?, updated_at = ?, updated_by = ? WHERE setting_key = ?",
                value, LocalDateTime.now(), userId, key);
        if (updated == 0) {
            jdbcTemplate.update("INSERT INTO system_setting(setting_key, setting_value, updated_at, updated_by) VALUES (?, ?, ?, ?)",
                    key, value, LocalDateTime.now(), userId);
        }
    }
}
