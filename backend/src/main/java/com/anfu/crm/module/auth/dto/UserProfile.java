package com.anfu.crm.module.auth.dto;

import java.time.LocalDateTime;

public record UserProfile(
        Long id,
        String phone,
        String name,
        String role,
        String status,
        String realName,
        boolean idVerified,
        String idCardMasked,
        LocalDateTime createdAt
) {
}
