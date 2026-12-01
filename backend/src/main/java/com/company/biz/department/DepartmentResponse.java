package com.company.biz.department;

public record DepartmentResponse(
    Long id,
    String code,
    String name,
    boolean active,
    int version
) {

    public static DepartmentResponse from(Department department) {
        return new DepartmentResponse(
            department.getId(),
            department.getCode(),
            department.getName(),
            department.isActive(),
            department.getVersion()
        );
    }
}
