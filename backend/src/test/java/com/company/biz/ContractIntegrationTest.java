package com.company.biz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.company.biz.audit.AuditRecordRepository;
import com.company.biz.common.ApiException;
import com.company.biz.contract.ContractChangeRepository;
import com.company.biz.contract.ContractChangeResponse;
import com.company.biz.contract.ContractProjectRepository;
import com.company.biz.contract.ContractRepository;
import com.company.biz.contract.ContractResponse;
import com.company.biz.contract.ContractService;
import com.company.biz.contract.ContractStatus;
import com.company.biz.contract.ContractType;
import com.company.biz.contract.ContractVersionRequest;
import com.company.biz.contract.CreateContractChangeRequest;
import com.company.biz.contract.CreateContractRequest;
import com.company.biz.contract.ProjectAllocationRequest;
import com.company.biz.counterparty.Counterparty;
import com.company.biz.counterparty.CounterpartyRepository;
import com.company.biz.counterparty.CounterpartyType;
import com.company.biz.department.Department;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.invoice.InvoiceProjectAllocationRepository;
import com.company.biz.invoice.InvoiceRepository;
import com.company.biz.project.BusinessProjectRepository;
import com.company.biz.project.ProjectDepartmentChangeRepository;
import com.company.biz.project.ProjectService;
import com.company.biz.project.ProjectTypeDefinition;
import com.company.biz.project.ProjectTypeRepository;
import com.company.biz.user.BusinessRole;
import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import java.math.BigDecimal;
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
class ContractIntegrationTest {

    @Autowired
    private ContractService contractService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Autowired
    private ProjectTypeRepository projectTypeRepository;

    @Autowired
    private BusinessProjectRepository projectRepository;

    @Autowired
    private ProjectDepartmentChangeRepository projectDepartmentChangeRepository;

    @Autowired
    private ContractProjectRepository contractProjectRepository;

    @Autowired
    private ContractChangeRepository contractChangeRepository;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private InvoiceProjectAllocationRepository invoiceAllocationRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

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
        projectDepartmentChangeRepository.deleteAll();
        projectRepository.deleteAll();
        counterpartyRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        projectTypeRepository.deleteAll();
        ProjectTypeDefinition type = new ProjectTypeDefinition();
        type.setCode("R_AND_D");
        type.setName("研发");
        type.setSortOrder(10);
        projectTypeRepository.save(type);
    }

    @Test
    void activatesIncomeContractOnlyWhenProjectRatiosTotalOneHundredPercent() {
        var fixture = fixture();
        var projects = projects(fixture);
        var contract = contractService.create(
            fixture.entry().getId(),
            incomeRequest(fixture, projects.get(0).id(), projects.get(1).id())
        ).contract();

        assertThat(contract.status()).isEqualTo(ContractStatus.DRAFT);
        assertThat(contract.projectAllocations()).hasSize(2);

        assertThatThrownBy(() -> contractService.activate(
            fixture.entry().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        )).isInstanceOf(ApiException.class);

        var active = contractService.activate(
            fixture.head().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        );
        assertThat(active.status()).isEqualTo(ContractStatus.ACTIVE);
        assertThat(active.approvedBy().id()).isEqualTo(fixture.head().getId());
    }

    @Test
    void rejectsProjectRatiosThatDoNotEqualOneHundredPercent() {
        var fixture = fixture();
        var projects = projects(fixture);
        var request = new CreateContractRequest(
            "比例错误合同",
            null,
            ContractType.INCOME,
            fixture.customer().getId(),
            fixture.department().getId(),
            new BigDecimal("1000.00"),
            new BigDecimal("130.00"),
            new BigDecimal("870.00"),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2027, 12, 1),
            List.of(new ProjectAllocationRequest(projects.get(0).id(), new BigDecimal("0.500000")))
        );
        var contract = contractService.create(fixture.entry().getId(), request).contract();

        assertThatThrownBy(() -> contractService.activate(
            fixture.head().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        )).isInstanceOf(ApiException.class)
            .hasMessageContaining("100%");
    }

    @Test
    void rejectsCounterpartyTypeThatDoesNotMatchContractType() {
        var fixture = fixture();
        var projects = projects(fixture);
        assertThatThrownBy(() -> contractService.create(
            fixture.entry().getId(),
            new CreateContractRequest(
                "类型错误合同",
                null,
                ContractType.INCOME,
                fixture.supplier().getId(),
                fixture.department().getId(),
                BigDecimal.TEN,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                LocalDate.now(),
                null,
                null,
                List.of(new ProjectAllocationRequest(projects.get(0).id(), BigDecimal.ONE))
            )
        )).isInstanceOf(ApiException.class)
            .hasMessage("往来单位类型与合同类型不匹配");
    }

    @Test
    void approvedChangeUpdatesCurrentAmountsAndRejectedChangeDoesNot() {
        var fixture = fixture();
        var projects = projects(fixture);
        var contract = contractService.create(
            fixture.entry().getId(),
            incomeRequest(fixture, projects.get(0).id(), projects.get(1).id())
        ).contract();
        contract = contractService.activate(
            fixture.head().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        );

        ContractChangeResponse change = contractService.createChange(
            fixture.entry().getId(),
            contract.id(),
            new CreateContractChangeRequest(
                new BigDecimal("200.00"),
                new BigDecimal("26.00"),
                new BigDecimal("174.00"),
                "增加范围",
                null
            )
        );
        ContractChangeResponse approved = contractService.approveChange(
            fixture.head().getId(),
            contract.id(),
            change.id(),
            new ContractVersionRequest(change.version())
        );
        assertThat(approved.status().name()).isEqualTo("APPROVED");

        var detail = contractService.get(fixture.head().getId(), contract.id());
        assertThat(detail.contract().currentAmount().gross()).isEqualByComparingTo("1200.00");
        assertThat(detail.contract().currentAmount().tax()).isEqualByComparingTo("156.00");
        assertThat(detail.contract().currentAmount().net()).isEqualByComparingTo("1044.00");
    }

    @Test
    void approvedChangeCanReplaceProjectPlanRatios() {
        var fixture = fixture();
        var projects = projects(fixture);
        var contract = contractService.create(
            fixture.entry().getId(),
            incomeRequest(fixture, projects.get(0).id(), projects.get(1).id())
        ).contract();
        contract = contractService.activate(
            fixture.head().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        );

        var change = contractService.createChange(
            fixture.entry().getId(),
            contract.id(),
            new CreateContractChangeRequest(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                "调整项目占比",
                List.of(
                    new ProjectAllocationRequest(projects.get(0).id(), new BigDecimal("0.300000")),
                    new ProjectAllocationRequest(projects.get(1).id(), new BigDecimal("0.700000"))
                )
            )
        );
        contractService.approveChange(
            fixture.head().getId(),
            contract.id(),
            change.id(),
            new ContractVersionRequest(change.version())
        );

        var detail = contractService.get(fixture.head().getId(), contract.id());
        assertThat(detail.contract().projectAllocations())
            .extracting(ContractResponse.ProjectAllocation::allocationRatio)
            .containsExactlyInAnyOrder(new BigDecimal("0.300000"), new BigDecimal("0.700000"));
    }

    private Fixture fixture() {
        Department department = department("RD", "研发部");
        UserAccount entry = user("entry", department, BusinessRole.BUSINESS_ENTRY);
        UserAccount head = user("head", department, BusinessRole.DEPARTMENT_HEAD);
        Counterparty customer = counterparty("客户甲", CounterpartyType.CUSTOMER);
        Counterparty supplier = counterparty("供应商甲", CounterpartyType.SUPPLIER);
        return new Fixture(department, entry, head, customer, supplier);
    }

    private List<com.company.biz.project.ProjectResponse> projects(Fixture fixture) {
        return List.of("项目甲", "项目乙").stream()
            .map(name -> projectService.create(
                fixture.entry().getId(),
                new com.company.biz.project.CreateProjectRequest(
                    name,
                    null,
                    fixture.department().getId(),
                    fixture.head().getId(),
                    "R_AND_D",
                    LocalDate.of(2026, 12, 1),
                    LocalDate.of(2027, 12, 1)
                )
            ))
            .toList();
    }

    private CreateContractRequest incomeRequest(Fixture fixture, Long firstProject, Long secondProject) {
        return new CreateContractRequest(
            "测试收入合同",
            "EXT-2026-001",
            ContractType.INCOME,
            fixture.customer().getId(),
            fixture.department().getId(),
            new BigDecimal("1000.00"),
            new BigDecimal("130.00"),
            new BigDecimal("870.00"),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2027, 12, 1),
            List.of(
                new ProjectAllocationRequest(firstProject, new BigDecimal("0.600000")),
                new ProjectAllocationRequest(secondProject, new BigDecimal("0.400000"))
            )
        );
    }

    private Department department(String code, String name) {
        Department department = new Department();
        department.setCode(code);
        department.setName(name);
        return departmentRepository.saveAndFlush(department);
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
        assignment.setDepartment(department);
        user.replaceBusinessRoles(Set.of(assignment));
        return userRepository.saveAndFlush(user);
    }

    private Counterparty counterparty(String name, CounterpartyType type) {
        Counterparty counterparty = new Counterparty();
        counterparty.setCode("PARTY-" + type.name() + "-" + name.hashCode());
        counterparty.setName(name);
        counterparty.setPartyType(type);
        return counterpartyRepository.saveAndFlush(counterparty);
    }

    private record Fixture(
        Department department,
        UserAccount entry,
        UserAccount head,
        Counterparty customer,
        Counterparty supplier
    ) {
    }
}
