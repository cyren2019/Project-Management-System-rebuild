package com.company.biz.project;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import com.company.biz.common.PageResponse;
import com.company.biz.department.Department;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.security.BusinessAccessService;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final BusinessProjectRepository projectRepository;
    private final ProjectDepartmentChangeRepository departmentChangeRepository;
    private final DepartmentRepository departmentRepository;
    private final ProjectTypeRepository projectTypeRepository;
    private final UserAccountRepository userRepository;
    private final BusinessAccessService accessService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public ProjectService(
        BusinessProjectRepository projectRepository,
        ProjectDepartmentChangeRepository departmentChangeRepository,
        DepartmentRepository departmentRepository,
        ProjectTypeRepository projectTypeRepository,
        UserAccountRepository userRepository,
        BusinessAccessService accessService,
        AuditService auditService,
        JdbcTemplate jdbcTemplate
    ) {
        this.projectRepository = projectRepository;
        this.departmentChangeRepository = departmentChangeRepository;
        this.departmentRepository = departmentRepository;
        this.projectTypeRepository = projectTypeRepository;
        this.userRepository = userRepository;
        this.accessService = accessService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> list(
        Long userId,
        String keyword,
        Long departmentId,
        String projectTypeCode,
        ProjectStatus status,
        int page,
        int size
    ) {
        UserAccount user = accessService.requireBusinessUser(userId);
        if (departmentId != null) {
            accessService.requireRead(user, departmentId);
        }
        boolean allDepartments = accessService.isBusinessAdmin(user) || accessService.isGlobalViewer(user);
        Set<Long> visibleDepartmentIds = accessService.visibleDepartmentIds(user);

        Specification<BusinessProject> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String value = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(builder.or(
                    builder.like(builder.lower(root.get("name")), value),
                    builder.like(builder.lower(root.get("code")), value),
                    builder.like(builder.lower(root.get("description")), value)
                ));
            }
            if (departmentId != null) {
                predicates.add(builder.equal(root.get("department").get("id"), departmentId));
            } else if (!allDepartments) {
                predicates.add(visibleDepartmentIds.isEmpty()
                    ? builder.disjunction()
                    : root.get("department").get("id").in(visibleDepartmentIds));
            }
            if (projectTypeCode != null && !projectTypeCode.isBlank()) {
                predicates.add(builder.equal(root.get("projectType").get("code"), projectTypeCode));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };

        int pageNumber = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 200);
        Page<ProjectResponse> result = projectRepository.findAll(
            specification,
            PageRequest.of(pageNumber - 1, pageSize, Sort.by("createdAt").descending())
        ).map(ProjectResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(Long userId, Long projectId) {
        UserAccount user = accessService.requireBusinessUser(userId);
        BusinessProject project = requireProject(projectId);
        accessService.requireRead(user, project.getDepartment().getId());
        return ProjectResponse.from(project);
    }

    @Transactional
    public ProjectResponse create(Long userId, CreateProjectRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        accessService.requireWrite(actor, request.departmentId());
        validateDates(request.plannedStartDate(), request.plannedEndDate());

        Department department = requireActiveDepartment(request.departmentId());
        UserAccount owner = requireOwner(request.ownerId(), department.getId());
        ProjectTypeDefinition type = requireActiveType(request.projectTypeCode());

        BusinessProject project = new BusinessProject();
        project.setCode(nextProjectCode());
        project.setName(request.name().trim());
        project.setDescription(trimToNull(request.description()));
        project.setDepartment(department);
        project.setOwner(owner);
        project.setProjectType(type);
        project.setPlannedStartDate(request.plannedStartDate());
        project.setPlannedEndDate(request.plannedEndDate());
        project.setCreatedBy(userId);
        project = projectRepository.save(project);

        auditService.record(userId, "PROJECT_CREATED", "PROJECT", project.getId(), null, ProjectResponse.from(project), null);
        return ProjectResponse.from(project);
    }

    @Transactional
    public ProjectResponse update(Long userId, Long projectId, UpdateProjectRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        BusinessProject project = requireProject(projectId);
        accessService.requireWrite(actor, project.getDepartment().getId());
        requireVersion(project, request.version());
        validateDates(request.plannedStartDate(), request.plannedEndDate());

        UserAccount owner = requireOwner(request.ownerId(), project.getDepartment().getId());
        ProjectTypeDefinition type = requireActiveType(request.projectTypeCode());
        ProjectResponse before = ProjectResponse.from(project);
        project.setName(request.name().trim());
        project.setDescription(trimToNull(request.description()));
        project.setOwner(owner);
        project.setProjectType(type);
        project.setPlannedStartDate(request.plannedStartDate());
        project.setPlannedEndDate(request.plannedEndDate());
        project = projectRepository.saveAndFlush(project);
        ProjectResponse after = ProjectResponse.from(project);
        auditService.record(userId, "PROJECT_UPDATED", "PROJECT", projectId, before, after, null);
        return after;
    }

    @Transactional
    public ProjectResponse changeStatus(
        Long userId,
        Long projectId,
        ChangeProjectStatusRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        BusinessProject project = requireProject(projectId);
        accessService.requireWrite(actor, project.getDepartment().getId());
        requireVersion(project, request.version());
        if (!allowedTransition(project.getStatus(), request.status())) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "INVALID_PROJECT_STATUS_TRANSITION",
                "不允许从 " + project.getStatus() + " 变更为 " + request.status()
            );
        }
        LocalDate effectiveDate = request.effectiveDate() == null ? today() : request.effectiveDate();
        if (effectiveDate.isAfter(today())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FUTURE_DATE_NOT_ALLOWED", "项目状态生效日期不能晚于今天");
        }
        ProjectResponse before = ProjectResponse.from(project);
        project.setStatus(request.status());
        if (request.status() == ProjectStatus.COMPLETED || request.status() == ProjectStatus.TERMINATED) {
            project.setActualEndDate(effectiveDate);
        }
        project = projectRepository.saveAndFlush(project);
        ProjectResponse after = ProjectResponse.from(project);
        auditService.record(
            userId,
            "PROJECT_STATUS_CHANGED",
            "PROJECT",
            projectId,
            before,
            after,
            "生效日期：" + effectiveDate
        );
        return after;
    }

    @Transactional
    public ProjectResponse changeDepartment(
        Long userId,
        Long projectId,
        ChangeProjectDepartmentRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        accessService.requireBusinessAdmin(actor);
        BusinessProject project = requireProject(projectId);
        requireVersion(project, request.version());
        if (request.effectiveDate().isAfter(today())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FUTURE_DATE_NOT_ALLOWED", "部门变更生效日期不能晚于今天");
        }
        Department target = requireActiveDepartment(request.departmentId());
        if (target.getId().equals(project.getDepartment().getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DEPARTMENT_UNCHANGED", "目标部门与当前部门相同");
        }
        requireOwnerInDepartment(project.getOwner(), target.getId());

        ProjectResponse before = ProjectResponse.from(project);
        ProjectDepartmentChange change = new ProjectDepartmentChange();
        change.setProject(project);
        change.setFromDepartment(project.getDepartment());
        change.setToDepartment(target);
        change.setEffectiveDate(request.effectiveDate());
        change.setReason(request.reason().trim());
        change.setChangedBy(actor);

        project.setDepartment(target);
        project = projectRepository.saveAndFlush(project);
        departmentChangeRepository.save(change);
        ProjectResponse after = ProjectResponse.from(project);
        auditService.record(
            userId,
            "PROJECT_DEPARTMENT_CHANGED",
            "PROJECT",
            projectId,
            before,
            after,
            request.reason().trim()
        );
        return after;
    }

    @Transactional
    public void deleteDraft(Long userId, Long projectId) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        BusinessProject project = requireProject(projectId);
        accessService.requireWrite(actor, project.getDepartment().getId());
        if (project.getStatus() != ProjectStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "PROJECT_NOT_DRAFT", "只有草稿项目可以直接删除");
        }
        ProjectResponse before = ProjectResponse.from(project);
        projectRepository.delete(project);
        auditService.record(userId, "PROJECT_DRAFT_DELETED", "PROJECT", projectId, before, null, null);
    }

    @Transactional(readOnly = true)
    public List<ProjectDepartmentHistoryResponse> departmentHistory(Long userId, Long projectId) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        BusinessProject project = requireProject(projectId);
        accessService.requireRead(actor, project.getDepartment().getId());
        return departmentChangeRepository.findByProjectIdOrderByChangedAtDesc(projectId).stream()
            .map(ProjectDepartmentHistoryResponse::from)
            .toList();
    }

    private BusinessProject requireProject(Long projectId) {
        return projectRepository.findById(projectId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PROJECT_NOT_FOUND", "项目不存在"));
    }

    private Department requireActiveDepartment(Long departmentId) {
        Department department = departmentRepository.findById(departmentId)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "DEPARTMENT_NOT_FOUND", "部门不存在"));
        if (!department.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DEPARTMENT_INACTIVE", "部门已停用");
        }
        return department;
    }

    private ProjectTypeDefinition requireActiveType(String code) {
        ProjectTypeDefinition type = projectTypeRepository.findById(code)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_TYPE_NOT_FOUND", "项目类型不存在"));
        if (!type.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_TYPE_INACTIVE", "项目类型已停用");
        }
        return type;
    }

    private UserAccount requireOwner(Long ownerId, Long departmentId) {
        UserAccount owner = userRepository.findWithAccessById(ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "OWNER_NOT_FOUND", "项目负责人不存在"));
        requireOwnerInDepartment(owner, departmentId);
        return owner;
    }

    private void requireOwnerInDepartment(UserAccount owner, Long departmentId) {
        if (!owner.isEnabled()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OWNER_DISABLED", "项目负责人账号已停用");
        }
        if (!accessService.belongsToDepartment(owner, departmentId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OWNER_NOT_IN_DEPARTMENT", "项目负责人不属于该部门");
        }
    }

    private void requireVersion(BusinessProject project, int version) {
        if (project.getVersion() != version) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "项目已被其他用户修改，请刷新后重试");
        }
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PROJECT_DATES", "计划结束日期不能早于开始日期");
        }
    }

    private boolean allowedTransition(ProjectStatus current, ProjectStatus target) {
        return switch (current) {
            case DRAFT -> target == ProjectStatus.IN_PROGRESS;
            case IN_PROGRESS -> target == ProjectStatus.COMPLETED || target == ProjectStatus.TERMINATED;
            case COMPLETED, TERMINATED -> target == ProjectStatus.ARCHIVED;
            case ARCHIVED -> false;
        };
    }

    private String nextProjectCode() {
        Long sequence = jdbcTemplate.queryForObject("select nextval('project_code_seq')", Long.class);
        int year = today().getYear();
        return "PRJ-%d-%06d".formatted(year, sequence);
    }

    private LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Shanghai"));
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
