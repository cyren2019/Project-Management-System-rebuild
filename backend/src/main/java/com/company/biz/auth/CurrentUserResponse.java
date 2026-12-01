package com.company.biz.auth;

import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserDepartmentMembership;
import java.util.Comparator;
import java.util.List;

public record CurrentUserResponse(
    Long id,
    String username,
    String displayName,
    boolean systemAdmin,
    boolean mustChangePassword,
    List<DepartmentAccess> departments,
    List<BusinessAccess> businessRoles
) {

    public static CurrentUserResponse from(UserAccount user) {
        List<DepartmentAccess> departments = user.getDepartmentMemberships().stream()
            .sorted(Comparator.comparing(item -> item.getDepartment().getCode()))
            .map(item -> new DepartmentAccess(
                item.getDepartment().getId(),
                item.getDepartment().getCode(),
                item.getDepartment().getName(),
                item.isPrimaryDepartment()
            ))
            .toList();

        List<BusinessAccess> roles = user.getBusinessRoles().stream()
            .sorted(Comparator.comparing(BusinessRoleAssignment::getRole))
            .map(CurrentUserResponse::role)
            .toList();

        return new CurrentUserResponse(
            user.getId(),
            user.getUsername(),
            user.getDisplayName(),
            user.isSystemAdmin(),
            user.isMustChangePassword(),
            departments,
            roles
        );
    }

    private static BusinessAccess role(BusinessRoleAssignment assignment) {
        return new BusinessAccess(
            assignment.getRole().name(),
            assignment.getDepartment() == null ? null : assignment.getDepartment().getId(),
            assignment.getDepartment() == null ? null : assignment.getDepartment().getCode(),
            assignment.getDepartment() == null ? null : assignment.getDepartment().getName()
        );
    }

    public record DepartmentAccess(
        Long id,
        String code,
        String name,
        boolean primary
    ) {
    }

    public record BusinessAccess(
        String role,
        Long departmentId,
        String departmentCode,
        String departmentName
    ) {
    }
}
