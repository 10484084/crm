package com.anfu.crm.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAdminRequest(
        @NotBlank(message = "请输入姓名") String name,
        @NotBlank(message = "请输入账号")
        @Pattern(regexp = "^[A-Za-z0-9_]{3,32}$", message = "账号需为 3-32 位字母、数字或下划线")
        String phone,
        @NotBlank(message = "请输入初始密码")
        @Size(min = 6, max = 32, message = "密码长度需为 6-32 位")
        String password
) {
}
