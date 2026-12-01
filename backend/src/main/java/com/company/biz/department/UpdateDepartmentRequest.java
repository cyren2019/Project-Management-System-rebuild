package com.company.biz.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateDepartmentRequest(
    @NotBlank(message = "请输入部门名称")
    @Size(max = 120, message = "部门名称不能超过 120 字")
    String name,
    boolean active,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
