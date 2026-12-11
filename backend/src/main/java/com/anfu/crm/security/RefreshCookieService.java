package com.anfu.crm.security;

import com.anfu.crm.common.error.BizException;
import com.anfu.crm.common.error.ErrorCode;
import com.anfu.crm.config.CrmProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 刷新令牌 Cookie 的统一读写，供密码登录与企业微信免登录共用。
 */
@Component
@RequiredArgsConstructor
public class RefreshCookieService {

    private final CrmProperties properties;

    public String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        String cookieName = properties.getAuth().getCookieName();
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        throw new BizException(ErrorCode.UNAUTHORIZED);
    }

    public void write(HttpServletResponse response, String token) {
        CrmProperties.Auth auth = properties.getAuth();
        ResponseCookie cookie = ResponseCookie.from(auth.getCookieName(), token)
                .httpOnly(true)
                .secure(auth.isCookieSecure())
                .sameSite(auth.getCookieSameSite())
                .path("/api/auth")
                .maxAge(auth.getRefreshTokenTtl())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clear(HttpServletResponse response) {
        CrmProperties.Auth auth = properties.getAuth();
        ResponseCookie cookie = ResponseCookie.from(auth.getCookieName(), "")
                .httpOnly(true)
                .secure(auth.isCookieSecure())
                .sameSite(auth.getCookieSameSite())
                .path("/api/auth")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
