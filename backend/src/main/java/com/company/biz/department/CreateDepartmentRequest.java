package com.company.biz.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateDepartmentRequest(
    @NotBlank(message = "请输入部门编码")
    @Pattern(regexp = "[A-Za-z0-9_-]{2,32}", message = "部门编码只能包含字母、数字、下划线或连字符")
    String code,
    @NotBlank(message = "请输入部门名称")
    @Size(max = 120, message = "部门名称不能超过 120 字")
    String name
) {
}
