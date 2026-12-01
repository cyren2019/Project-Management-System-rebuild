package com.company.biz.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ChangeProjectDepartmentRequest(
    @NotNull(message = "请选择目标部门")
    Long departmentId,
    @NotNull(message = "请选择生效日期")
    LocalDate effectiveDate,
    @NotBlank(message = "请填写部门变更原因")
    @Size(max = 1000, message = "变更原因不能超过 1000 字")
    String reason,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
