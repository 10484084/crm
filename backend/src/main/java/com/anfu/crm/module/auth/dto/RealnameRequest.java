package com.anfu.crm.module.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RealnameRequest(
        @NotBlank(message = "请输入真实姓名") String realName,
        @NotBlank(message = "请输入身份证号") String idCard
) {
}
