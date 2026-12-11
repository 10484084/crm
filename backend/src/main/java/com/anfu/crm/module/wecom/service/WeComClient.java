package com.anfu.crm.module.wecom.service;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.config.CrmProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 企业微信服务端接口调用：access_token 缓存、通讯录成员拉取、OAuth 用户识别。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WeComClient {

    private static final String BASE = "https://qyapi.weixin.qq.com/cgi-bin";

    private final CrmProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final Map<String, CachedToken> tokens = new ConcurrentHashMap<>();

    public record WeComUser(String userid, String name, String mobile) {
    }

    public List<WeComUser> listUsers() {
        CrmProperties.Wecom wecom = properties.getWecom();
        long departmentId = wecom.getDepartmentId() == null ? 1L : wecom.getDepartmentId();
        List<String> userids = new ArrayList<>();
        String cursor = null;
        do {
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("department_id", departmentId);
            payload.put("limit", 1000);
            if (StringUtils.hasText(cursor)) {
                payload.put("cursor", cursor);
            }
            JsonNode body = post(BASE + "/user/list_id?access_token=" + accessToken(true), payload);
            for (JsonNode node : body.path("dept_user")) {
                String userid = text(node, "userid");
                if (StringUtils.hasText(userid)) {
                    userids.add(userid);
                }
            }
            cursor = text(body, "next_cursor");
        } while (StringUtils.hasText(cursor));

        List<WeComUser> users = new ArrayList<>();
        for (String userid : userids) {
            try {
                users.add(getUser(userid));
            } catch (RuntimeException ex) {
                log.warn("同步时读取企微成员详情失败，先按 UserID 建号 userid={}: {}", userid, ex.getMessage());
                users.add(new WeComUser(userid, null, null));
            }
        }
        return users;
    }

    public WeComUser getUser(String userid) {
        JsonNode body = get(BASE + "/user/get?access_token=" + accessToken(false)
                + "&userid=" + encode(userid));
        return new WeComUser(userid, text(body, "name"), text(body, "mobile"));
    }

    public String resolveUseridByCode(String code) {
        JsonNode body = get(BASE + "/auth/getuserinfo?access_token=" + accessToken(false)
                + "&code=" + encode(code));
        String userid = text(body, "userid");
        if (!StringUtils.hasText(userid)) {
            userid = text(body, "UserId");
        }
        if (!StringUtils.hasText(userid)) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "企业微信未返回成员身份，请从企业微信工作台打开");
        }
        return userid;
    }

    public void sendTextToUser(String userid, String content) {
        CrmProperties.Wecom wecom = properties.getWecom();
        if (!StringUtils.hasText(userid)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信 UserID 不能为空");
        }
        long agentId;
        try {
            agentId = Long.parseLong(wecom.getAgentId());
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信 AgentId 配置不正确");
        }
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("touser", userid);
        payload.put("msgtype", "text");
        payload.put("agentid", agentId);
        payload.put("text", Map.of("content", content));
        JsonNode result = post(BASE + "/message/send?access_token=" + accessToken(false), payload);
        String invalidUser = text(result, "invaliduser");
        if (StringUtils.hasText(invalidUser)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "企业微信消息发送失败，无效成员：" + invalidUser);
        }
    }

    private String accessToken(boolean contact) {
        CrmProperties.Wecom wecom = properties.getWecom();
        String secret = contact ? wecom.getContactSecret() : wecom.getSecret();
        if (!StringUtils.hasText(wecom.getCorpId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "未配置企业微信 CorpID");
        }
        if (!StringUtils.hasText(secret)) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    contact ? "未配置企业微信通讯录同步 Secret" : "未配置企业微信应用 Secret");
        }
        String cacheKey = (contact ? "contact:" : "app:") + secret;
        CachedToken cached = tokens.get(cacheKey);
        if (cached != null && cached.expireAt() > System.currentTimeMillis()) {
            return cached.token();
        }
        synchronized (tokens) {
            cached = tokens.get(cacheKey);
            if (cached != null && cached.expireAt() > System.currentTimeMillis()) {
                return cached.token();
            }
            JsonNode body = get(BASE + "/gettoken?corpid=" + encode(wecom.getCorpId())
                    + "&corpsecret=" + encode(secret));
            String token = body.path("access_token").asText();
            long expiresIn = body.path("expires_in").asLong(7200);
            if (!StringUtils.hasText(token)) {
                throw new BizException(ErrorCode.INTERNAL, "企业微信 access_token 获取失败");
            }
            tokens.put(cacheKey, new CachedToken(token, System.currentTimeMillis() + (expiresIn - 300) * 1000));
            return token;
        }
    }

    private JsonNode get(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BizException(ErrorCode.INTERNAL, "企业微信接口请求失败：HTTP " + response.statusCode());
            }
            JsonNode body = objectMapper.readTree(response.body());
            int errcode = body.path("errcode").asInt(0);
            if (errcode != 0) {
                String message = "企业微信接口返回错误：" + errcode + " " + body.path("errmsg").asText();
                log.warn(message);
                throw new BizException(ErrorCode.BAD_REQUEST, message);
            }
            return body;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BizException(ErrorCode.INTERNAL, "企业微信接口请求被中断");
        } catch (IOException ex) {
            log.warn("企业微信接口访问失败: {}", ex.getMessage());
            throw new BizException(ErrorCode.INTERNAL, "企业微信接口访问失败：" + ex.getMessage());
        }
    }

    private JsonNode post(String url, Object payload) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BizException(ErrorCode.INTERNAL, "企业微信接口请求失败：HTTP " + response.statusCode());
            }
            JsonNode body = objectMapper.readTree(response.body());
            int errcode = body.path("errcode").asInt(0);
            if (errcode != 0) {
                String message = "企业微信接口返回错误：" + errcode + " " + body.path("errmsg").asText();
                log.warn(message);
                throw new BizException(ErrorCode.BAD_REQUEST, message);
            }
            return body;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BizException(ErrorCode.INTERNAL, "企业微信接口请求被中断");
        } catch (IOException ex) {
            log.warn("企业微信接口访问失败: {}", ex.getMessage());
            throw new BizException(ErrorCode.INTERNAL, "企业微信接口访问失败：" + ex.getMessage());
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private record CachedToken(String token, long expireAt) {
    }
}
