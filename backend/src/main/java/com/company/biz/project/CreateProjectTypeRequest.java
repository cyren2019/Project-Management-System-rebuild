package com.company.biz.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateProjectTypeRequest(
    @NotBlank(message = "请输入项目类型编码")
    @Pattern(regexp = "[A-Za-z0-9_]{2,32}", message = "类型编码只能包含字母、数字和下划线")
    String code,
    @NotBlank(message = "请输入项目类型名称")
    @Size(max = 80, message = "类型名称不能超过 80 字")
    String name,
    int sortOrder
) {
}
