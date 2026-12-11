package com.anfu.crm.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1\\d{10}$", message = "请输入正确的 11 位手机号")
        String phone,
        @NotBlank(message = "请输入密码")
        @Size(min = 6, max = 32, message = "密码长度需为 6-32 位")
        String password,
        @NotBlank(message = "请输入短信验证码")
        @Pattern(regexp = "^\\d{6}$", message = "请输入 6 位短信验证码")
        String smsCode
) {
}
