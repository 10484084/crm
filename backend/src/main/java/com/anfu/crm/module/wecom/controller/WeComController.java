package com.anfu.crm.module.wecom.controller;

import com.anfu.crm.config.CrmProperties;
import com.anfu.crm.module.auth.dto.AuthResult;
import com.anfu.crm.module.wecom.service.WeComService;
import com.anfu.crm.security.RefreshCookieService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 企业微信免登录、通讯录回调入口。全部位于 /api/public 下，无需登录态。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class WeComController {

    private final WeComService weComService;
    private final RefreshCookieService refreshCookieService;
    private final CrmProperties properties;

    @GetMapping("/api/public/wecom/authorize")
    public void authorize(@RequestParam(defaultValue = "/workbench") String redirect,
                          HttpServletResponse response) throws IOException {
        try {
            response.sendRedirect(weComService.authorizeUrl(safeRedirect(redirect)));
        } catch (RuntimeException ex) {
            log.warn("企业微信免登录跳转失败: {}", ex.getMessage());
            response.sendRedirect(baseUrl() + "/login?wecom_error=" + encode(ex.getMessage()));
        }
    }

    @GetMapping("/api/public/wecom/oauth/callback")
    public void oauthCallback(@RequestParam(required = false) String code,
                              @RequestParam(required = false) String state,
                              HttpServletResponse response) throws IOException {
        String base = baseUrl();
        if (!StringUtils.hasText(code)) {
            response.sendRedirect(base + "/login?wecom_error=" + encode("企业微信未返回授权码，请重试"));
            return;
        }
        try {
            AuthResult result = weComService.loginByCode(code);
            refreshCookieService.write(response, result.refreshToken());
            response.sendRedirect(base + safeRedirect(state));
        } catch (RuntimeException ex) {
            log.warn("企业微信免登录失败: {}", ex.getMessage());
            response.sendRedirect(base + "/login?wecom_error=" + encode(ex.getMessage()));
        }
    }

    @GetMapping("/api/public/wecom/callback")
    public String verifyCallback(@RequestParam("msg_signature") String signature,
                                 @RequestParam String timestamp,
                                 @RequestParam String nonce,
                                 @RequestParam String echostr) {
        return weComService.verifyCallback(signature, timestamp, nonce, echostr);
    }

    @PostMapping("/api/public/wecom/callback")
    public String handleCallback(@RequestParam("msg_signature") String signature,
                                 @RequestParam String timestamp,
                                 @RequestParam String nonce,
                                 @RequestBody String body) {
        return weComService.handleCallback(signature, timestamp, nonce, body);
    }

    private String baseUrl() {
        String base = properties.getWecom().getPublicBaseUrl();
        if (!StringUtils.hasText(base)) {
            return "";
        }
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    private static String safeRedirect(String value) {
        if (!StringUtils.hasText(value) || !value.startsWith("/") || value.startsWith("//")) {
            return "/workbench";
        }
        return value;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
