package com.anfu.crm.module.user.dto;

import java.time.LocalDateTime;

public record UserView(
        Long id,
        String phone,
        String name,
        String role,
        String status,
        String realName,
        Boolean idVerified,
        LocalDateTime createdAt,
        String source,
        String wecomUserid
) {
}
