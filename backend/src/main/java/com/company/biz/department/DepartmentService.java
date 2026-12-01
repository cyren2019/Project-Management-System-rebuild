package com.company.biz.department;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import com.company.biz.user.UserDepartmentMembership;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final UserAccountRepository userRepository;
    private final AuditService auditService;

    public DepartmentService(
        DepartmentRepository departmentRepository,
        UserAccountRepository userRepository,
        AuditService auditService
    ) {
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listAccessible(Long userId) {
        UserAccount user = userRepository.findWithAccessById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "登录状态已失效"));
        boolean allAccess = user.isSystemAdmin()
            || user.getBusinessRoles().stream()
                .anyMatch(role -> role.getRole() == com.company.biz.user.BusinessRole.BUSINESS_ADMIN)
            || user.getBusinessRoles().stream()
                .anyMatch(role -> role.getRole() == com.company.biz.user.BusinessRole.VIEWER
                    && role.getDepartment() == null);
        if (allAccess) {
            return departmentRepository.findAllByOrderByCodeAsc().stream()
                .map(DepartmentResponse::from)
                .toList();
        }

        Map<Long, Department> departments = new LinkedHashMap<>();
        user.getDepartmentMemberships().stream()
            .map(UserDepartmentMembership::getDepartment)
            .forEach(department -> departments.put(department.getId(), department));
        user.getBusinessRoles().stream()
            .map(BusinessRoleAssignment::getDepartment)
            .filter(department -> department != null)
            .forEach(department -> departments.put(department.getId(), department));

        return departments.values().stream()
            .sorted(Comparator.comparing(Department::getCode))
            .map(DepartmentResponse::from)
            .toList();
    }

    @Transactional
    public DepartmentResponse create(Long operatorId, CreateDepartmentRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        String name = request.name().trim();
        if (departmentRepository.existsByCode(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "DEPARTMENT_CODE_EXISTS", "部门编码已存在");
        }
        if (departmentRepository.existsByName(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "DEPARTMENT_NAME_EXISTS", "部门名称已存在");
        }
        Department department = new Department();
        department.setCode(code);
        department.setName(name);
        department = departmentRepository.save(department);
        auditService.record(
            operatorId,
            "DEPARTMENT_CREATED",
            "DEPARTMENT",
            department.getId(),
            null,
            DepartmentResponse.from(department),
            null
        );
        return DepartmentResponse.from(department);
    }

    @Transactional
    public DepartmentResponse update(
        Long operatorId,
        Long departmentId,
        UpdateDepartmentRequest request
    ) {
        Department department = departmentRepository.findById(departmentId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DEPARTMENT_NOT_FOUND", "部门不存在"));
        if (department.getVersion() != request.version()) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "部门已被其他用户修改，请刷新后重试");
        }
        String name = request.name().trim();
        if (!department.getName().equals(name) && departmentRepository.existsByName(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "DEPARTMENT_NAME_EXISTS", "部门名称已存在");
        }
        DepartmentResponse before = DepartmentResponse.from(department);
        department.setName(name);
        department.setActive(request.active());
        department = departmentRepository.saveAndFlush(department);
        DepartmentResponse after = DepartmentResponse.from(department);
        auditService.record(
            operatorId,
            "DEPARTMENT_UPDATED",
            "DEPARTMENT",
            departmentId,
            before,
            after,
            null
        );
        return after;
    }
}
