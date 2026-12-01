package com.company.biz.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record UserAccessRequest(
    boolean systemAdmin,
    @NotNull List<@Valid DepartmentMembershipInput> departments,
    @NotNull List<@Valid BusinessRoleInput> roles,
    @NotNull Integer version
) {

    public record DepartmentMembershipInput(
        @NotNull Long departmentId,
        boolean primary
    ) {
    }

    public record BusinessRoleInput(
        @NotNull BusinessRole role,
        Long departmentId
    ) {
    }
}
