package com.anfu.crm.module.auth.dto;

public record TokenResponse(
        String accessToken,
        long expiresIn,
        UserProfile user
) {
    public static TokenResponse of(AuthResult result) {
        return new TokenResponse(result.accessToken(), result.expiresIn(), result.user());
    }
}
