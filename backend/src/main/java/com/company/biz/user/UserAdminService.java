package com.company.biz.user;

import com.company.biz.audit.AuditService;
import com.company.biz.auth.CurrentUserResponse;
import com.company.biz.common.ApiException;
import com.company.biz.department.Department;
import com.company.biz.department.DepartmentRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

    private final UserAccountRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserAdminService(
        UserAccountRepository userRepository,
        DepartmentRepository departmentRepository,
        PasswordEncoder passwordEncoder,
        AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> list() {
        return userRepository.findAllByOrderByUsernameAsc().stream()
            .map(UserSummaryResponse::from)
            .toList();
    }

    @Transactional
    public UserSummaryResponse create(Long operatorId, CreateUserRequest request) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_EXISTS", "用户名已存在");
        }
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.initialPassword()));
        user.setSystemAdmin(request.systemAdmin());
        user.setMustChangePassword(true);
        user = userRepository.save(user);
        UserSummaryResponse response = UserSummaryResponse.from(user);
        auditService.record(operatorId, "USER_CREATED", "USER", user.getId(), null, response, null);
        return response;
    }

    @Transactional
    public UserSummaryResponse updateAccess(
        Long operatorId,
        Long userId,
        UserAccessRequest request
    ) {
        UserAccount user = requireUser(userId);
        if (user.getVersion() != request.version()) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "用户已被其他操作修改，请刷新后重试");
        }
        if (user.isSystemAdmin() && !request.systemAdmin()
            && userRepository.countBySystemAdminTrue() <= 1) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "LAST_SYSTEM_ADMIN",
                "不能移除最后一个系统管理员"
            );
        }

        Set<Long> departmentIds = new LinkedHashSet<>();
        request.departments().forEach(item -> {
            if (!departmentIds.add(item.departmentId())) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "DUPLICATE_DEPARTMENT",
                    "部门成员关系不能重复"
                );
            }
        });
        List<Department> departments = departmentRepository.findAllById(departmentIds);
        if (departments.size() != departmentIds.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DEPARTMENT_NOT_FOUND", "部分部门不存在");
        }
        long primaryCount = request.departments().stream().filter(UserAccessRequest.DepartmentMembershipInput::primary).count();
        if (!departments.isEmpty() && primaryCount != 1) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "PRIMARY_DEPARTMENT_REQUIRED",
                "存在部门成员关系时必须指定一个主部门"
            );
        }

        Set<BusinessRoleAssignment> assignments = new HashSet<>();
        Set<String> roleKeys = new HashSet<>();
        for (UserAccessRequest.BusinessRoleInput roleInput : request.roles()) {
            Long departmentId = roleInput.departmentId();
            if (roleInput.role() == BusinessRole.BUSINESS_ADMIN) {
                if (departmentId != null) {
                    throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_ROLE_SCOPE",
                        "经营管理员必须是公司全局角色"
                    );
                }
            } else if (roleInput.role() != BusinessRole.VIEWER) {
                if (departmentId == null || !departmentIds.contains(departmentId)) {
                    throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_ROLE_SCOPE",
                        "部门业务角色必须对应已授权的部门"
                    );
                }
            } else if (departmentId != null && !departmentIds.contains(departmentId)) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ROLE_SCOPE",
                    "查看角色引用了未授权部门"
                );
            }

            String roleKey = roleInput.role() + ":" + (departmentId == null ? "GLOBAL" : departmentId);
            if (!roleKeys.add(roleKey)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_ROLE", "业务角色不能重复");
            }
            BusinessRoleAssignment assignment = new BusinessRoleAssignment();
            assignment.setRole(roleInput.role());
            assignment.setDepartment(
                departmentId == null ? null : departmentRepository.getReferenceById(departmentId)
            );
            assignments.add(assignment);
        }

        Map<String, Object> before = accessSnapshot(user);
        Long primaryDepartmentId = request.departments().stream()
            .filter(UserAccessRequest.DepartmentMembershipInput::primary)
            .map(UserAccessRequest.DepartmentMembershipInput::departmentId)
            .findFirst()
            .orElse(null);
        user.setSystemAdmin(request.systemAdmin());
        user.replaceDepartmentMemberships(new ArrayList<>(departments), primaryDepartmentId);
        user.replaceBusinessRoles(assignments);
        user = userRepository.saveAndFlush(user);
        UserSummaryResponse response = UserSummaryResponse.from(user);
        auditService.record(operatorId, "USER_ACCESS_UPDATED", "USER", userId, before, response, null);
        return response;
    }

    @Transactional
    public void resetPassword(Long operatorId, Long userId, ResetPasswordRequest request) {
        UserAccount user = requireUser(userId);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        auditService.record(
            operatorId,
            "PASSWORD_RESET",
            "USER",
            userId,
            null,
            Map.of("mustChangePassword", true),
            null
        );
    }

    private UserAccount requireUser(Long userId) {
        return userRepository.findWithAccessById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "用户不存在"));
    }

    private Map<String, Object> accessSnapshot(UserAccount user) {
        CurrentUserResponse current = CurrentUserResponse.from(user);
        return Map.of(
            "systemAdmin", current.systemAdmin(),
            "departments", current.departments(),
            "businessRoles", current.businessRoles()
        );
    }
}
