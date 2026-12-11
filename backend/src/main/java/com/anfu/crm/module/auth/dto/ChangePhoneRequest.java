package com.anfu.crm.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangePhoneRequest(
        @NotBlank(message = "请输入新手机号")
        @Pattern(regexp = "^1\\d{10}$", message = "请输入正确的 11 位手机号")
        String newPhone,
        @NotBlank(message = "请输入短信验证码")
        @Pattern(regexp = "^\\d{6}$", message = "请输入 6 位短信验证码")
        String smsCode
) {
}
