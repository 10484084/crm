package com.anfu.crm.module.user.dto;

public record UserStats(
        long pending,
        long sales,
        long frozen,
        long admins
) {
}
