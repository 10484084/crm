package com.anfu.crm.module.auth.controller;

import com.anfu.crm.common.api.ApiResponse;
import com.anfu.crm.module.auth.dto.AuthResult;
import com.anfu.crm.module.auth.dto.ChangePasswordRequest;
import com.anfu.crm.module.auth.dto.ChangePhoneRequest;
import com.anfu.crm.module.auth.dto.LoginRequest;
import com.anfu.crm.module.auth.dto.RealnameRequest;
import com.anfu.crm.module.auth.dto.RegisterRequest;
import com.anfu.crm.module.auth.dto.SmsCodeRequest;
import com.anfu.crm.module.auth.dto.TokenResponse;
import com.anfu.crm.module.auth.dto.UserProfile;
import com.anfu.crm.module.auth.service.AuthService;
import com.anfu.crm.module.auth.service.SmsCodeService;
import com.anfu.crm.security.RateLimitService;
import com.anfu.crm.security.RefreshCookieService;
import com.anfu.crm.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SmsCodeService smsCodeService;
    private final RefreshCookieService refreshCookieService;
    private final RateLimitService rateLimitService;

    @PostMapping("/api/mobile/auth/login")
    public ApiResponse<TokenResponse> mobileLogin(@Valid @RequestBody LoginRequest request,
                                                  HttpServletResponse response,
                                                  HttpServletRequest httpRequest) {
        AuthResult result = loginWithRateLimit(request, false, httpRequest);
        refreshCookieService.write(response, result.refreshToken());
        return ApiResponse.ok(TokenResponse.of(result));
    }

    @PostMapping("/api/admin/auth/login")
    public ApiResponse<TokenResponse> adminLogin(@Valid @RequestBody LoginRequest request,
                                                 HttpServletResponse response,
                                                 HttpServletRequest httpRequest) {
        AuthResult result = loginWithRateLimit(request, true, httpRequest);
        refreshCookieService.write(response, result.refreshToken());
        return ApiResponse.ok(TokenResponse.of(result));
    }

    @PostMapping("/api/auth/refresh")
    public ApiResponse<TokenResponse> refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = refreshCookieService.read(request);
        AuthResult result = authService.refresh(refreshToken);
        refreshCookieService.write(response, result.refreshToken());
        return ApiResponse.ok(TokenResponse.of(result));
    }

    @PostMapping("/api/auth/logout")
    public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(refreshCookieService.read(request), SecurityUtils.currentUserIdOrNull());
        refreshCookieService.clear(response);
        return ApiResponse.ok();
    }

    @GetMapping("/api/mobile/auth/me")
    public ApiResponse<UserProfile> me() {
        return ApiResponse.ok(authService.me(SecurityUtils.current().id()));
    }

    @PutMapping("/api/mobile/auth/realname")
    public ApiResponse<UserProfile> realname(@Valid @RequestBody RealnameRequest request) {
        return ApiResponse.ok(authService.realname(SecurityUtils.current().id(), request));
    }

    @PutMapping("/api/mobile/account/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(SecurityUtils.current().id(), request);
        return ApiResponse.ok();
    }

    @PutMapping("/api/mobile/account/phone")
    public ApiResponse<Void> changePhone(@Valid @RequestBody ChangePhoneRequest request) {
        authService.changePhone(SecurityUtils.current().id(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/api/public/auth/sms-code")
    public ApiResponse<SmsCodeService.SmsSendResult> sendSmsCode(@Valid @RequestBody SmsCodeRequest request) {
        return ApiResponse.ok(smsCodeService.send(request.phone()));
    }

    @PostMapping("/api/public/auth/register")
    public ApiResponse<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ApiResponse.ok();
    }

    private AuthResult loginWithRateLimit(LoginRequest request, boolean adminOnly, HttpServletRequest httpRequest) {
        String key = "crm:rate:login:" + httpRequest.getRemoteAddr() + ":" + request.phone();
        rateLimitService.consume(key, 5, Duration.ofMinutes(15), "登录尝试过于频繁，请15分钟后再试");
        AuthResult result = authService.login(request, adminOnly);
        rateLimitService.reset(key);
        return result;
    }
}
