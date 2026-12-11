package com.anfu.crm.module.auth.dto;

public record AuthResult(
        String accessToken,
        String refreshToken,
        long expiresIn,
        UserProfile user
) {
}
