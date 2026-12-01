package com.company.biz.user;

import com.company.biz.auth.CurrentUserResponse;
import java.util.Comparator;
import java.util.List;

public record UserSummaryResponse(
    Long id,
    String username,
    String displayName,
    boolean enabled,
    boolean systemAdmin,
    boolean mustChangePassword,
    int version,
    List<CurrentUserResponse.DepartmentAccess> departments,
    List<CurrentUserResponse.BusinessAccess> businessRoles
) {

    public static UserSummaryResponse from(UserAccount user) {
        CurrentUserResponse current = CurrentUserResponse.from(user);
        return new UserSummaryResponse(
            user.getId(),
            user.getUsername(),
            user.getDisplayName(),
            user.isEnabled(),
            user.isSystemAdmin(),
            user.isMustChangePassword(),
            user.getVersion(),
            current.departments(),
            current.businessRoles().stream()
                .sorted(Comparator.comparing(CurrentUserResponse.BusinessAccess::role))
                .toList()
        );
    }
}
