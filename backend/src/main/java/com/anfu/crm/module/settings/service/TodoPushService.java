package com.anfu.crm.module.settings.service;

import com.anfu.crm.config.CrmProperties;
import com.anfu.crm.module.settings.dto.SettingsDtos.PushResult;
import com.anfu.crm.module.settings.dto.SettingsDtos.PushSettings;
import com.anfu.crm.module.wecom.service.WeComClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.StringJoiner;

@Slf4j
@Service
@RequiredArgsConstructor
public class TodoPushService {

    private final SystemSettingService settingService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final CrmProperties properties;
    private final WeComClient weComClient;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public PushResult testSend() {
        PushSettings settings = settingService.push();
        if (settings.webhook() == null || !settings.webhook().startsWith(SystemSettingService.WEBHOOK_PREFIX)) {
            throw new com.anfu.crm.common.error.BizException(com.anfu.crm.common.error.ErrorCode.BAD_REQUEST,
                    "请先保存正确的企业微信群机器人 Webhook 地址");
        }
        return deliver(settings.webhook(), "安付 CRM 待办推送测试\n发送时间："
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), 0);
    }

    @Scheduled(cron = "0 * * * * *", zone = "Asia/Shanghai")
    public void scheduledPush() {
        PushSettings settings = settingService.push();
        String today = LocalDate.now().toString();
        if (!settings.enabled() && !settings.personal()) {
            return;
        }
        if (!settings.pushTime().equals(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                || today.equals(settingService.lastScheduledPushDate())) {
            return;
        }
        settingService.markScheduledPush(today);
        List<SalesTodo> recipients = recipients(settings);
        if (settings.enabled() && StringUtils.hasText(settings.webhook())) {
            StringJoiner content = new StringJoiner("\n");
            content.add("【安付 CRM 今日待办】");
            int total = 0;
            for (SalesTodo recipient : recipients) {
                content.add(recipient.name() + "：" + (recipient.titles().isEmpty() ? "今日无待办" : recipient.titles().size() + " 项"));
                recipient.titles().stream().limit(5).forEach(title -> content.add("- " + title));
                total += recipient.titles().size();
            }
            if (total == 0) {
                content.add("今日无待办");
            }
            deliver(settings.webhook(), content.toString(), recipients.size());
        }
        if (settings.personal()) {
            pushPersonal(recipients);
        }
    }

    private List<SalesTodo> recipients(PushSettings settings) {
        List<SalesUser> users;
        if ("SELECTED".equals(settings.scope())) {
            String placeholders = String.join(",", settings.ownerIds().stream().map(id -> "?").toList());
            users = jdbcTemplate.query("SELECT id, name, wecom_userid FROM sys_user WHERE role = 'SALES' AND status = 'ACTIVE' AND id IN ("
                            + placeholders + ") ORDER BY id",
                    (rs, rowNum) -> new SalesUser(rs.getLong("id"), rs.getString("name"), rs.getString("wecom_userid")),
                    settings.ownerIds().toArray());
        } else {
            users = jdbcTemplate.query("SELECT id, name, wecom_userid FROM sys_user WHERE role = 'SALES' AND status = 'ACTIVE' ORDER BY id",
                    (rs, rowNum) -> new SalesUser(rs.getLong("id"), rs.getString("name"), rs.getString("wecom_userid")));
        }
        return users.stream().map(user -> new SalesTodo(user.name(), user.wecomUserid(), jdbcTemplate.query(
                "SELECT title FROM todo WHERE owner_id = ? AND done = 0 AND CAST(due_at AS DATE) = ? ORDER BY due_at",
                (rs, rowNum) -> rs.getString("title"), user.id(), LocalDate.now()))).toList();
    }

    private void pushPersonal(List<SalesTodo> recipients) {
        if (!properties.getWecom().isEnabled()) {
            log.info("个人企微待办推送已跳过：企业微信集成未启用");
            return;
        }
        int success = 0;
        int failed = 0;
        for (SalesTodo recipient : recipients) {
            if (!StringUtils.hasText(recipient.wecomUserid()) || recipient.titles().isEmpty()) {
                continue;
            }
            try {
                weComClient.sendTextToUser(recipient.wecomUserid(), personalContent(recipient));
                success++;
            } catch (RuntimeException ex) {
                failed++;
                log.warn("个人企微待办推送失败 {}: {}", recipient.name(), ex.getMessage());
            }
        }
        if (success + failed > 0) {
            jdbcTemplate.update("INSERT INTO todo_push_log(success, message, recipient_count, pushed_at) VALUES (?, ?, ?, ?)",
                    failed == 0, "个人企微推送：成功 " + success + " 人，失败 " + failed + " 人", success, LocalDateTime.now());
        }
    }

    private String personalContent(SalesTodo recipient) {
        StringJoiner content = new StringJoiner("\n");
        content.add("【安付 CRM 今日待办】");
        content.add(recipient.name() + "，今天有 " + recipient.titles().size() + " 项待办：");
        recipient.titles().stream().limit(10).forEach(title -> content.add("- " + title));
        if (recipient.titles().size() > 10) {
            content.add("……还有 " + (recipient.titles().size() - 10) + " 项，请登录系统查看");
        }
        return content.toString();
    }

    private PushResult deliver(String webhook, String content, int recipientCount) {
        boolean success = false;
        String message;
        try {
            String body = objectMapper.writeValueAsString(java.util.Map.of("msgtype", "text",
                    "text", java.util.Map.of("content", content)));
            HttpRequest request = HttpRequest.newBuilder(URI.create(webhook)).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int errorCode = response.statusCode() >= 200 && response.statusCode() < 300
                    ? objectMapper.readTree(response.body()).path("errcode").asInt(-1) : -1;
            success = errorCode == 0;
            message = success ? "发送成功" : truncate("企微返回失败：HTTP " + response.statusCode() + " " + response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            message = "发送中断";
        } catch (Exception ex) {
            message = truncate("发送失败：" + ex.getMessage());
            log.warn("待办推送失败: {}", ex.getMessage());
        }
        jdbcTemplate.update("INSERT INTO todo_push_log(success, message, recipient_count, pushed_at) VALUES (?, ?, ?, ?)",
                success, message, recipientCount, LocalDateTime.now());
        return new PushResult(success, message, LocalDateTime.now(), recipientCount);
    }

    private String truncate(String value) {
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }

    private record SalesUser(Long id, String name, String wecomUserid) {
    }

    private record SalesTodo(String name, String wecomUserid, List<String> titles) {
    }
}
