package com.company.biz.project;

import java.time.Instant;
import java.time.LocalDate;

public record ProjectDepartmentHistoryResponse(
    Long id,
    ProjectResponse.DepartmentRef fromDepartment,
    ProjectResponse.DepartmentRef toDepartment,
    LocalDate effectiveDate,
    String reason,
    Long changedById,
    String changedByName,
    Instant changedAt
) {

    public static ProjectDepartmentHistoryResponse from(ProjectDepartmentChange change) {
        return new ProjectDepartmentHistoryResponse(
            change.getId(),
            new ProjectResponse.DepartmentRef(
                change.getFromDepartment().getId(),
                change.getFromDepartment().getCode(),
                change.getFromDepartment().getName()
            ),
            new ProjectResponse.DepartmentRef(
                change.getToDepartment().getId(),
                change.getToDepartment().getCode(),
                change.getToDepartment().getName()
            ),
            change.getEffectiveDate(),
            change.getReason(),
            change.getChangedBy().getId(),
            change.getChangedBy().getDisplayName(),
            change.getChangedAt()
        );
    }
}
