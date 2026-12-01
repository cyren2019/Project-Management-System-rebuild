package com.company.biz.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
    @NotBlank(message = "请输入新密码")
    @Size(min = 12, max = 100, message = "密码至少 12 位")
    String newPassword
) {
}
