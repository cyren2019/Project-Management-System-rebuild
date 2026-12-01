package com.company.biz.project;

import java.time.Instant;
import java.time.LocalDate;

public record ProjectResponse(
    Long id,
    String code,
    String name,
    String description,
    DepartmentRef department,
    UserRef owner,
    TypeRef type,
    ProjectStatus status,
    LocalDate plannedStartDate,
    LocalDate plannedEndDate,
    LocalDate actualEndDate,
    int version,
    Instant createdAt
) {

    public static ProjectResponse from(BusinessProject project) {
        return new ProjectResponse(
            project.getId(),
            project.getCode(),
            project.getName(),
            project.getDescription(),
            new DepartmentRef(
                project.getDepartment().getId(),
                project.getDepartment().getCode(),
                project.getDepartment().getName()
            ),
            new UserRef(project.getOwner().getId(), project.getOwner().getDisplayName()),
            new TypeRef(project.getProjectType().getCode(), project.getProjectType().getName()),
            project.getStatus(),
            project.getPlannedStartDate(),
            project.getPlannedEndDate(),
            project.getActualEndDate(),
            project.getVersion(),
            project.getCreatedAt()
        );
    }

    public record DepartmentRef(Long id, String code, String name) {
    }

    public record UserRef(Long id, String displayName) {
    }

    public record TypeRef(String code, String name) {
    }
}
