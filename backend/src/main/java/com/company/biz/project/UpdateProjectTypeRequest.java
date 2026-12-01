package com.company.biz.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProjectTypeRequest(
    @NotBlank(message = "请输入项目类型名称")
    @Size(max = 80, message = "类型名称不能超过 80 字")
    String name,
    boolean active,
    int sortOrder,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
