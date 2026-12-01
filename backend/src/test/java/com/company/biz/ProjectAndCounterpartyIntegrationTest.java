package com.company.biz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.company.biz.audit.AuditRecordRepository;
import com.company.biz.common.ApiException;
import com.company.biz.counterparty.CounterpartyService;
import com.company.biz.counterparty.CounterpartyStatus;
import com.company.biz.counterparty.CounterpartyRepository;
import com.company.biz.contract.ContractChangeRepository;
import com.company.biz.contract.ContractProjectRepository;
import com.company.biz.contract.ContractRepository;
import com.company.biz.counterparty.CounterpartyType;
import com.company.biz.counterparty.CreateCounterpartyRequest;
import com.company.biz.department.Department;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.invoice.InvoiceProjectAllocationRepository;
import com.company.biz.invoice.InvoiceRepository;
import com.company.biz.project.BusinessProjectRepository;
import com.company.biz.project.ChangeProjectDepartmentRequest;
import com.company.biz.project.ChangeProjectStatusRequest;
import com.company.biz.project.CreateProjectRequest;
import com.company.biz.project.ProjectDepartmentChangeRepository;
import com.company.biz.project.ProjectService;
import com.company.biz.project.ProjectStatus;
import com.company.biz.project.ProjectTypeDefinition;
import com.company.biz.project.ProjectTypeRepository;
import com.company.biz.user.BusinessRole;
import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ProjectAndCounterpartyIntegrationTest {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private CounterpartyService counterpartyService;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Autowired
    private ContractChangeRepository contractChangeRepository;

    @Autowired
    private ContractProjectRepository contractProjectRepository;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private InvoiceProjectAllocationRepository invoiceAllocationRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private ProjectTypeRepository projectTypeRepository;

    @Autowired
    private BusinessProjectRepository projectRepository;

    @Autowired
    private ProjectDepartmentChangeRepository departmentChangeRepository;

    @Autowired
    private AuditRecordRepository auditRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        auditRepository.deleteAll();
        invoiceAllocationRepository.deleteAll();
        invoiceRepository.deleteRedInvoices();
        invoiceRepository.deleteNormalInvoices();
        contractChangeRepository.deleteAll();
        contractProjectRepository.deleteAll();
        contractRepository.deleteAll();
        counterpartyRepository.deleteAll();
        departmentChangeRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        projectTypeRepository.deleteAll();
        projectTypeRepository.save(type("R_AND_D", "研发"));
    }

    @Test
    void entryUserCreatesProjectInOwnDepartment() {
        Department department = department("RD", "研发部");
        UserAccount entry = user("entry", department, BusinessRole.BUSINESS_ENTRY);
        UserAccount owner = user("owner", department, BusinessRole.DEPARTMENT_HEAD);

        var project = projectService.create(
            entry.getId(),
            new CreateProjectRequest(
                "智能控制器",
                "研发项目",
                department.getId(),
                owner.getId(),
                "R_AND_D",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
            )
        );

        assertThat(project.code()).startsWith("PRJ-2026-");
        assertThat(project.status()).isEqualTo(ProjectStatus.DRAFT);
        assertThat(project.department().id()).isEqualTo(department.getId());
        assertThat(project.owner().id()).isEqualTo(owner.getId());
    }

    @Test
    void departmentTransferRequiresAdminAndCreatesHistory() {
        Department oldDepartment = department("RD", "研发部");
        Department newDepartment = department("OPS", "运营部");
        UserAccount admin = user("admin", oldDepartment, BusinessRole.BUSINESS_ADMIN);
        UserAccount owner = user("owner", oldDepartment, BusinessRole.DEPARTMENT_HEAD);
        addMembership(owner, newDepartment, true);

        var project = projectService.create(
            owner.getId(),
            new CreateProjectRequest(
                "迁移项目",
                null,
                oldDepartment.getId(),
                owner.getId(),
                "R_AND_D",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
            )
        );

        assertThatThrownBy(() -> projectService.changeDepartment(
            owner.getId(),
            project.id(),
            new ChangeProjectDepartmentRequest(
                newDepartment.getId(),
                LocalDate.of(2026, 6, 1),
                "组织调整",
                project.version()
            )
        )).isInstanceOf(ApiException.class);

        var changed = projectService.changeDepartment(
            admin.getId(),
            project.id(),
            new ChangeProjectDepartmentRequest(
                newDepartment.getId(),
                LocalDate.of(2026, 6, 1),
                "组织调整",
                project.version()
            )
        );

        assertThat(changed.department().id()).isEqualTo(newDepartment.getId());
        assertThat(projectService.departmentHistory(admin.getId(), project.id()))
            .singleElement()
            .satisfies(history -> {
                assertThat(history.fromDepartment().id()).isEqualTo(oldDepartment.getId());
                assertThat(history.toDepartment().id()).isEqualTo(newDepartment.getId());
                assertThat(history.reason()).isEqualTo("组织调整");
            });
    }

    @Test
    void projectStatusMustFollowTheDefinedLifecycle() {
        Department department = department("RD", "研发部");
        UserAccount owner = user("owner", department, BusinessRole.DEPARTMENT_HEAD);
        var project = projectService.create(
            owner.getId(),
            new CreateProjectRequest(
                "状态项目",
                null,
                department.getId(),
                owner.getId(),
                "R_AND_D",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
            )
        );

        var active = projectService.changeStatus(
            owner.getId(),
            project.id(),
            new ChangeProjectStatusRequest(
                ProjectStatus.IN_PROGRESS,
                LocalDate.of(2026, 3, 1),
                project.version()
            )
        );
        assertThatThrownBy(() -> projectService.changeStatus(
            owner.getId(),
            project.id(),
            new ChangeProjectStatusRequest(
                ProjectStatus.ARCHIVED,
                LocalDate.of(2026, 3, 2),
                active.version()
            )
        )).isInstanceOf(ApiException.class);
    }

    @Test
    void counterpartyNamesAreUniqueCaseInsensitively() {
        Department department = department("RD", "研发部");
        UserAccount entry = user("entry", department, BusinessRole.BUSINESS_ENTRY);

        var created = counterpartyService.create(
            entry.getId(),
            new CreateCounterpartyRequest("Acme Ltd", CounterpartyType.BOTH, null, null, null)
        );

        assertThat(created.code()).startsWith("PARTY-2026-");
        assertThatThrownBy(() -> counterpartyService.create(
            entry.getId(),
            new CreateCounterpartyRequest("acme ltd", CounterpartyType.CUSTOMER, null, null, null)
        )).isInstanceOf(ApiException.class);
        assertThat(created.status()).isEqualTo(CounterpartyStatus.ACTIVE);
    }

    private Department department(String code, String name) {
        Department department = new Department();
        department.setCode(code);
        department.setName(name);
        return departmentRepository.saveAndFlush(department);
    }

    private ProjectTypeDefinition type(String code, String name) {
        ProjectTypeDefinition type = new ProjectTypeDefinition();
        type.setCode(code);
        type.setName(name);
        type.setSortOrder(10);
        return type;
    }

    private UserAccount user(String username, Department department, BusinessRole role) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setDisplayName(username);
        user.setPasswordHash(passwordEncoder.encode("Secret12345!"));
        user.setMustChangePassword(false);
        user.replaceDepartmentMemberships(List.of(department), department.getId());
        BusinessRoleAssignment assignment = new BusinessRoleAssignment();
        assignment.setRole(role);
        if (role != BusinessRole.BUSINESS_ADMIN) {
            assignment.setDepartment(department);
        }
        user.replaceBusinessRoles(Set.of(assignment));
        return userRepository.saveAndFlush(user);
    }

    private void addMembership(UserAccount user, Department department, boolean primary) {
        List<Department> departments = user.getDepartmentMemberships().stream()
            .map(item -> item.getDepartment())
            .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        departments.add(department);
        Long primaryId = primary ? department.getId() : user.getDepartmentMemberships().stream()
            .filter(item -> item.isPrimaryDepartment())
            .map(item -> item.getDepartment().getId())
            .findFirst()
            .orElse(department.getId());
        user.replaceDepartmentMemberships(departments, primaryId);
        userRepository.saveAndFlush(user);
    }
}
