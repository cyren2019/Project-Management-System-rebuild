package com.company.biz.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateProjectRequest(
    @NotBlank(message = "请输入项目名称")
    @Size(max = 200, message = "项目名称不能超过 200 字")
    String name,
    @Size(max = 5000, message = "项目说明不能超过 5000 字")
    String description,
    @NotNull(message = "请选择经营部门")
    Long departmentId,
    @NotNull(message = "请选择项目负责人")
    Long ownerId,
    @NotBlank(message = "请选择项目类型")
    String projectTypeCode,
    @NotNull(message = "请选择计划开始日期")
    LocalDate plannedStartDate,
    @NotNull(message = "请选择计划结束日期")
    LocalDate plannedEndDate
) {
}
