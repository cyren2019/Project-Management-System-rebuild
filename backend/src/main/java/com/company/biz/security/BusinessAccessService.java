package com.company.biz.security;

import com.company.biz.common.ApiException;
import com.company.biz.user.BusinessRole;
import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import com.company.biz.user.UserDepartmentMembership;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusinessAccessService {

    private final UserAccountRepository userRepository;

    public BusinessAccessService(UserAccountRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserAccount requireBusinessUser(Long userId) {
        UserAccount user = userRepository.findWithAccessById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "登录状态已失效"));
        if (user.getBusinessRoles().isEmpty()) {
            throw forbidden("当前账号没有经营业务权限");
        }
        return user;
    }

    public boolean isBusinessAdmin(UserAccount user) {
        return user.getBusinessRoles().stream()
            .anyMatch(role -> role.getRole() == BusinessRole.BUSINESS_ADMIN);
    }

    public boolean isGlobalViewer(UserAccount user) {
        return user.getBusinessRoles().stream()
            .anyMatch(role -> role.getRole() == BusinessRole.VIEWER && role.getDepartment() == null);
    }

    public boolean canRead(UserAccount user, Long departmentId) {
        return isBusinessAdmin(user)
            || isGlobalViewer(user)
            || user.getBusinessRoles().stream()
                .anyMatch(role -> role.getDepartment() != null
                    && role.getDepartment().getId().equals(departmentId));
    }

    public boolean canWrite(UserAccount user, Long departmentId) {
        return isBusinessAdmin(user)
            || user.getBusinessRoles().stream()
                .anyMatch(role -> role.getDepartment() != null
                    && role.getDepartment().getId().equals(departmentId)
                    && (role.getRole() == BusinessRole.BUSINESS_ENTRY
                        || role.getRole() == BusinessRole.DEPARTMENT_HEAD));
    }

    public boolean canApprove(UserAccount user, Long departmentId) {
        return isBusinessAdmin(user)
            || user.getBusinessRoles().stream()
                .anyMatch(role -> role.getDepartment() != null
                    && role.getDepartment().getId().equals(departmentId)
                    && role.getRole() == BusinessRole.DEPARTMENT_HEAD);
    }

    public boolean canWriteAnywhere(UserAccount user) {
        return isBusinessAdmin(user)
            || user.getBusinessRoles().stream()
                .anyMatch(role -> role.getRole() == BusinessRole.BUSINESS_ENTRY
                    || role.getRole() == BusinessRole.DEPARTMENT_HEAD);
    }

    public Set<Long> visibleDepartmentIds(UserAccount user) {
        return user.getBusinessRoles().stream()
            .map(BusinessRoleAssignment::getDepartment)
            .filter(department -> department != null)
            .map(department -> department.getId())
            .collect(Collectors.toSet());
    }

    public boolean belongsToDepartment(UserAccount user, Long departmentId) {
        return user.getDepartmentMemberships().stream()
            .map(UserDepartmentMembership::getDepartment)
            .anyMatch(department -> department.getId().equals(departmentId));
    }

    public void requireRead(UserAccount user, Long departmentId) {
        if (!canRead(user, departmentId)) {
            throw forbidden("没有权限查看该部门项目");
        }
    }

    public void requireWrite(UserAccount user, Long departmentId) {
        if (!canWrite(user, departmentId)) {
            throw forbidden("没有权限修改该部门项目");
        }
    }

    public void requireApprove(UserAccount user, Long departmentId) {
        if (!canApprove(user, departmentId)) {
            throw forbidden("没有权限审批该部门合同");
        }
    }

    public void requireBusinessAdmin(UserAccount user) {
        if (!isBusinessAdmin(user)) {
            throw forbidden("该操作需要经营管理员权限");
        }
    }

    private ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
