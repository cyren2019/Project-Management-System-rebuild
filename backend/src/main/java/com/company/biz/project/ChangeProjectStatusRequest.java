package com.company.biz.project;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ChangeProjectStatusRequest(
    @NotNull(message = "请选择目标状态")
    ProjectStatus status,
    LocalDate effectiveDate,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
