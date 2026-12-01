package com.company.biz.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
    @NotBlank(message = "请输入当前密码") String currentPassword,
    @NotBlank(message = "请输入新密码")
    @Size(min = 12, max = 100, message = "密码至少 12 位")
    String newPassword
) {
}
