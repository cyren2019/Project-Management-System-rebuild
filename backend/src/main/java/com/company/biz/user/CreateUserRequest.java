package com.company.biz.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
    @NotBlank(message = "请输入用户名")
    @Pattern(regexp = "[A-Za-z0-9._-]{3,80}", message = "用户名只能包含字母、数字、点、下划线或连字符")
    String username,
    @NotBlank(message = "请输入姓名")
    @Size(max = 120, message = "姓名不能超过 120 字")
    String displayName,
    @NotBlank(message = "请输入初始密码")
    @Size(min = 12, max = 100, message = "密码至少 12 位")
    String initialPassword,
    boolean systemAdmin
) {
}
