package com.company.biz.project;

public record ProjectTypeResponse(
    String code,
    String name,
    boolean active,
    int sortOrder,
    int version
) {

    public static ProjectTypeResponse from(ProjectTypeDefinition item) {
        return new ProjectTypeResponse(
            item.getCode(),
            item.getName(),
            item.isActive(),
            item.getSortOrder(),
            item.getVersion()
        );
    }
}
