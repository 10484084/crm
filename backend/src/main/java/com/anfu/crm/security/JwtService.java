package com.anfu.crm.security;

import com.anfu.crm.config.CrmProperties;
import com.anfu.crm.module.user.entity.SysUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtService {

    private final SecretKey key;
    private final CrmProperties.Auth auth;

    public JwtService(CrmProperties properties) {
        this.auth = properties.getAuth();
        this.key = Keys.hmacShaKeyFor(auth.getJwtSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(SysUser user) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole())
                .claim("name", user.getName())
                .claim("phone", user.getPhone())
                .claim("tv", user.getTokenVersion() == null ? 0 : user.getTokenVersion())
                .issuedAt(new Date(now))
                .expiration(new Date(now + auth.getAccessTokenTtl().toMillis()))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long accessTokenTtlSeconds() {
        return auth.getAccessTokenTtl().toSeconds();
    }

    public CrmProperties.Auth auth() {
        return auth;
    }
}
