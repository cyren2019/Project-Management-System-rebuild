package com.company.biz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.company.biz.audit.AuditRecordRepository;
import com.company.biz.common.ApiException;
import com.company.biz.contract.ContractChangeRepository;
import com.company.biz.contract.ContractProjectRepository;
import com.company.biz.contract.ContractRepository;
import com.company.biz.contract.ContractService;
import com.company.biz.contract.ContractStatus;
import com.company.biz.contract.ContractType;
import com.company.biz.contract.ContractVersionRequest;
import com.company.biz.contract.ChangeContractStatusRequest;
import com.company.biz.contract.CreateContractChangeRequest;
import com.company.biz.contract.CreateContractRequest;
import com.company.biz.contract.ProjectAllocationRequest;
import com.company.biz.counterparty.Counterparty;
import com.company.biz.counterparty.CounterpartyRepository;
import com.company.biz.counterparty.CounterpartyType;
import com.company.biz.department.Department;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.invoice.CreateInvoiceRequest;
import com.company.biz.invoice.CreateRedInvoiceRequest;
import com.company.biz.invoice.InvoiceAllocationRequest;
import com.company.biz.invoice.InvoiceKind;
import com.company.biz.invoice.InvoiceProjectAllocationRepository;
import com.company.biz.invoice.InvoiceRepository;
import com.company.biz.invoice.InvoiceResponse;
import com.company.biz.invoice.InvoiceService;
import com.company.biz.invoice.InvoiceStatus;
import com.company.biz.invoice.InvoiceVersionRequest;
import com.company.biz.invoice.VoidInvoiceRequest;
import com.company.biz.project.BusinessProjectRepository;
import com.company.biz.project.ChangeProjectStatusRequest;
import com.company.biz.project.CreateProjectRequest;
import com.company.biz.project.ProjectDepartmentChangeRepository;
import com.company.biz.project.ProjectResponse;
import com.company.biz.project.ProjectService;
import com.company.biz.project.ProjectStatus;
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
class InvoiceIntegrationTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private ContractService contractService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private InvoiceProjectAllocationRepository invoiceAllocationRepository;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private ContractProjectRepository contractProjectRepository;

    @Autowired
    private ContractChangeRepository contractChangeRepository;

    @Autowired
    private CounterpartyRepository counterpartyRepository;

    @Autowired
    private ProjectDepartmentChangeRepository projectDepartmentChangeRepository;

    @Autowired
    private BusinessProjectRepository projectRepository;

    @Autowired
    private ProjectTypeRepository projectTypeRepository;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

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
    void confirmsInvoiceAndPreservesProjectDepartmentSnapshot() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );

        assertThat(draft.kind()).isEqualTo(InvoiceKind.NORMAL);
        assertThat(draft.status()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(draft.allocations())
            .allSatisfy(allocation -> assertThat(allocation.accountingDepartment().id())
                .isEqualTo(fixture.department().getId()));

        InvoiceResponse confirmed = invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );

        assertThat(confirmed.status()).isEqualTo(InvoiceStatus.CONFIRMED);
        assertThat(confirmed.confirmedBy().id()).isEqualTo(fixture.entry().getId());
        assertThat(confirmed.confirmedAt()).isNotNull();
        assertThat(auditRepository.findAll())
            .anyMatch(record -> record.getAction().equals("INVOICE_CONFIRMED"));
    }

    @Test
    void rejectsAllocationToProjectThatIsNotLinkedToIncomeContract() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        var unlinked = project(fixture, "未关联项目");

        assertThatThrownBy(() -> invoiceService.create(
            fixture.entry().getId(),
            request(
                income,
                List.of(
                    new InvoiceAllocationRequest(
                        income.firstProjectId(),
                        new BigDecimal("600.00")
                    ),
                    new InvoiceAllocationRequest(unlinked.id(), new BigDecimal("400.00"))
                )
            )
        ))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("未关联");
    }

    @Test
    void rejectsAllocationWhenSumDoesNotEqualInvoiceNet() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);

        assertThatThrownBy(() -> createInvoice(
            fixture,
            income,
            new BigDecimal("500.00"),
            new BigDecimal("300.00")
        ))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("合计");
    }

    @Test
    void redInvoiceReversesOriginalAndCannotExceedOriginalAmount() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );
        InvoiceResponse normal = invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );

        InvoiceResponse red = invoiceService.createRed(
            fixture.entry().getId(),
            normal.id(),
            null
        );

        assertThat(red.kind()).isEqualTo(InvoiceKind.RED);
        assertThat(red.status()).isEqualTo(InvoiceStatus.CONFIRMED);
        assertThat(red.amounts().gross()).isEqualByComparingTo("-1130.00");
        assertThat(red.amounts().tax()).isEqualByComparingTo("-130.00");
        assertThat(red.amounts().net()).isEqualByComparingTo("-1000.00");
        assertThat(red.invoiceDate()).isEqualTo(normal.invoiceDate());
        assertThat(red.periodMonth()).isEqualTo(normal.periodMonth());
        assertThat(red.originalInvoice().id()).isEqualTo(normal.id());
        assertThat(red.allocations())
            .extracting(InvoiceResponse.AllocationView::allocatedNetAmount)
            .containsExactly(
                new BigDecimal("-600.00"),
                new BigDecimal("-400.00")
            );
        var currentNormal = invoiceRepository.findDetailedById(normal.id()).orElseThrow();
        assertThatThrownBy(() -> invoiceService.voidInvoice(
            fixture.entry().getId(),
            normal.id(),
            new VoidInvoiceRequest("Void after red", currentNormal.getVersion())
        ))
            .isInstanceOfSatisfying(ApiException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("CONFIRMED_RED_INVOICE_EXISTS")
            );

        assertThatThrownBy(() -> invoiceService.createRed(
            fixture.entry().getId(),
            normal.id(),
            null
        ))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("不能超过");
    }

    @Test
    void supportsPartialRedInvoicesWithReasonAndPerProjectCaps() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );
        InvoiceResponse normal = invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );

        InvoiceResponse partial = invoiceService.createRed(
            fixture.entry().getId(),
            normal.id(),
            new CreateRedInvoiceRequest(
                null,
                null,
                null,
                null,
                new BigDecimal("-339.00"),
                new BigDecimal("-39.00"),
                new BigDecimal("-300.00"),
                List.of(new InvoiceAllocationRequest(
                    income.firstProjectId(),
                    new BigDecimal("-300.00")
                )),
                "Partial service reduction"
            )
        );
        assertThat(partial.amounts().net()).isEqualByComparingTo("-300.00");
        assertThat(partial.allocations())
            .singleElement()
            .satisfies(allocation -> {
                assertThat(allocation.projectId()).isEqualTo(income.firstProjectId());
                assertThat(allocation.allocatedNetAmount())
                    .isEqualByComparingTo("-300.00");
            });

        assertThatThrownBy(() -> invoiceService.createRed(
            fixture.entry().getId(),
            normal.id(),
            new CreateRedInvoiceRequest(
                null,
                null,
                null,
                null,
                new BigDecimal("-341.00"),
                new BigDecimal("-40.00"),
                new BigDecimal("-301.00"),
                List.of(new InvoiceAllocationRequest(
                    income.firstProjectId(),
                    new BigDecimal("-301.00")
                )),
                "Exceed project cap"
            )
        ))
            .isInstanceOfSatisfying(ApiException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("RED_PROJECT_ALLOCATION_EXCEEDED")
            );

        assertThatThrownBy(() -> invoiceService.createRed(
            fixture.entry().getId(),
            normal.id(),
            new CreateRedInvoiceRequest(
                null,
                null,
                null,
                null,
                new BigDecimal("-113.00"),
                new BigDecimal("-13.00"),
                new BigDecimal("-100.00"),
                List.of(new InvoiceAllocationRequest(
                    income.firstProjectId(),
                    new BigDecimal("-100.00")
                )),
                " "
            )
        ))
            .isInstanceOfSatisfying(ApiException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("RED_INVOICE_REASON_REQUIRED")
            );
    }

    @Test
    void voidKeepsConfirmedInvoiceRecordAndRecordsReason() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );
        InvoiceResponse confirmed = invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );

        InvoiceResponse voided = invoiceService.voidInvoice(
            fixture.entry().getId(),
            confirmed.id(),
            new VoidInvoiceRequest("票面错误", confirmed.version())
        );

        assertThat(voided.status()).isEqualTo(InvoiceStatus.VOID);
        assertThat(voided.voidReason()).isEqualTo("票面错误");
        assertThat(voided.voidedBy().id()).isEqualTo(fixture.entry().getId());
        assertThat(invoiceRepository.count()).isEqualTo(1);
    }

    @Test
    void userFromAnotherDepartmentCannotWriteOrReadContractInvoices() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );

        assertThatThrownBy(() -> invoiceService.get(
            fixture.outsider().getId(),
            draft.id()
        )).isInstanceOf(ApiException.class);

        assertThatThrownBy(() -> invoiceService.create(
            fixture.outsider().getId(),
            request(
                income,
                List.of(
                    new InvoiceAllocationRequest(
                        income.firstProjectId(),
                        new BigDecimal("600.00")
                    ),
                    new InvoiceAllocationRequest(
                        income.secondProjectId(),
                        new BigDecimal("400.00")
                    )
                )
            )
        )).isInstanceOf(ApiException.class);

        assertThat(invoiceService.list(
            fixture.outsider().getId(),
            null,
            null,
            null,
            null,
            null,
            1,
            20
        ).items()).isEmpty();
    }

    @Test
    void rejectsInvoiceAllocationForDraftProject() {
        Fixture fixture = fixture();
        ProjectResponse draftProject = rawProject(fixture, "Draft project");
        var contract = contractService.create(
            fixture.entry().getId(),
            new CreateContractRequest(
                "Income contract",
                "EXT-DRAFT-PROJECT",
                ContractType.INCOME,
                fixture.customer().getId(),
                fixture.department().getId(),
                new BigDecimal("1130.00"),
                new BigDecimal("130.00"),
                new BigDecimal("1000.00"),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 12, 1),
                List.of(new ProjectAllocationRequest(
                    draftProject.id(),
                    BigDecimal.ONE
                ))
            )
        ).contract();
        var active = contractService.activate(
            fixture.head().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        );

        assertThatThrownBy(() -> invoiceService.create(
            fixture.entry().getId(),
            request(
                new IncomeFixture(active.id(), draftProject.id(), draftProject.id()),
                List.of(new InvoiceAllocationRequest(
                    draftProject.id(),
                    new BigDecimal("1000.00")
                ))
            )
        ))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("不能确认发票收入");
    }

    @Test
    void rejectsConfirmationAfterProjectBecomesTerminated() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );
        var project = projectRepository.findById(income.firstProjectId()).orElseThrow();
        projectService.changeStatus(
            fixture.entry().getId(),
            project.getId(),
            new ChangeProjectStatusRequest(
                ProjectStatus.TERMINATED,
                LocalDate.of(2026, 12, 1),
                project.getVersion()
            )
        );

        assertThatThrownBy(() -> invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        ))
            .isInstanceOf(ApiException.class)
            .hasMessageContaining("不能确认发票收入");
    }

    @Test
    void refreshesAllocationDepartmentSnapshotWhenInvoiceIsConfirmed() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );
        var firstProject = projectRepository.findById(income.firstProjectId()).orElseThrow();
        firstProject.setDepartment(fixture.otherDepartment());
        projectRepository.saveAndFlush(firstProject);

        invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );

        var allocations = invoiceAllocationRepository
            .findByInvoiceIdOrderByIdAsc(draft.id());
        assertThat(allocations)
            .extracting(allocation -> allocation.getAccountingDepartment().getId())
            .containsExactly(
                fixture.otherDepartment().getId(),
                fixture.department().getId()
            );
    }

    @Test
    void filtersAndMasksCrossDepartmentInvoiceAmounts() {
        Fixture fixture = fixture();
        ProjectResponse localProject = project(fixture, "Local project");
        ProjectResponse otherProject = projectFor(
            fixture,
            fixture.outsider(),
            fixture.otherDepartment(),
            "Delivery B"
        );
        var contract = contractService.create(
            fixture.admin().getId(),
            new CreateContractRequest(
                "Cross department contract",
                "EXT-CROSS-DEPT",
                ContractType.INCOME,
                fixture.customer().getId(),
                fixture.department().getId(),
                new BigDecimal("1130.00"),
                new BigDecimal("130.00"),
                new BigDecimal("1000.00"),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 12, 1),
                List.of(
                    new ProjectAllocationRequest(localProject.id(), new BigDecimal("0.600000")),
                    new ProjectAllocationRequest(otherProject.id(), new BigDecimal("0.400000"))
                )
            )
        ).contract();
        var active = contractService.activate(
            fixture.admin().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        );
        IncomeFixture income = new IncomeFixture(
            active.id(),
            localProject.id(),
            otherProject.id()
        );
        InvoiceResponse draft = invoiceService.create(
            fixture.admin().getId(),
            request(
                income,
                List.of(
                    new InvoiceAllocationRequest(localProject.id(), new BigDecimal("600.00")),
                    new InvoiceAllocationRequest(otherProject.id(), new BigDecimal("400.00"))
                )
            )
        );
        InvoiceResponse confirmed = invoiceService.confirm(
            fixture.admin().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );

        InvoiceResponse allocationDepartmentView = invoiceService.get(
            fixture.outsider().getId(),
            confirmed.id()
        );
        assertThat(allocationDepartmentView.amountsVisible()).isFalse();
        assertThat(allocationDepartmentView.amounts()).isNull();
        assertThat(allocationDepartmentView.allocations())
            .singleElement()
            .satisfies(allocation -> {
                assertThat(allocation.projectId()).isEqualTo(otherProject.id());
                assertThat(allocation.allocatedNetAmount())
                    .isEqualByComparingTo("400.00");
            });
        assertThat(allocationDepartmentView.contract().counterparty().name())
            .isEqualTo(fixture.customer().getName());

        var byKeyword = invoiceService.list(
            fixture.outsider().getId(),
            "Delivery B",
            null,
            null,
            null,
            null,
            1,
            20
        );
        assertThat(byKeyword.total()).isEqualTo(1);
        assertThat(byKeyword.items()).hasSize(1);

        var byDepartment = invoiceService.list(
            fixture.outsider().getId(),
            null,
            null,
            fixture.otherDepartment().getId(),
            null,
            null,
            1,
            20
        );
        assertThat(byDepartment.total()).isEqualTo(1);

        var byContract = invoiceService.list(
            fixture.outsider().getId(),
            null,
            active.id(),
            null,
            null,
            null,
            1,
            20
        );
        assertThat(byContract.total()).isEqualTo(1);

        InvoiceResponse contractDepartmentView = invoiceService.get(
            fixture.entry().getId(),
            confirmed.id()
        );
        assertThat(contractDepartmentView.amountsVisible()).isTrue();
        assertThat(contractDepartmentView.amounts().net())
            .isEqualByComparingTo("1000.00");
        assertThat(contractDepartmentView.allocations())
            .singleElement()
            .extracting(InvoiceResponse.AllocationView::projectId)
            .isEqualTo(localProject.id());
    }

    @Test
    void redInvoiceUsesOriginalSnapshotAfterContractProjectPlanChanges() {
        Fixture fixture = fixture();
        IncomeFixture income = activeIncomeContract(fixture);
        InvoiceResponse draft = createInvoice(
            fixture,
            income,
            new BigDecimal("600.00"),
            new BigDecimal("400.00")
        );
        InvoiceResponse normal = invoiceService.confirm(
            fixture.entry().getId(),
            draft.id(),
            new InvoiceVersionRequest(draft.version())
        );
        var change = contractService.createChange(
            fixture.entry().getId(),
            income.contractId(),
            new CreateContractChangeRequest(
                BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2),
                "Remove original project from the plan",
                List.of(new ProjectAllocationRequest(
                    income.secondProjectId(),
                    BigDecimal.ONE
                ))
            )
        );
        contractService.approveChange(
            fixture.head().getId(),
            income.contractId(),
            change.id(),
            new ContractVersionRequest(change.version())
        );
        var contract = contractRepository.findById(income.contractId()).orElseThrow();
        contractService.changeStatus(
            fixture.head().getId(),
            income.contractId(),
            new ChangeContractStatusRequest(ContractStatus.COMPLETED, contract.getVersion())
        );

        InvoiceResponse red = invoiceService.createRed(
            fixture.entry().getId(),
            normal.id(),
            null
        );

        assertThat(red.contract().status()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(red.allocations())
            .extracting(InvoiceResponse.AllocationView::projectId)
            .containsExactly(income.firstProjectId(), income.secondProjectId());
        assertThat(red.allocations())
            .extracting(InvoiceResponse.AllocationView::allocatedNetAmount)
            .containsExactly(new BigDecimal("-600.00"), new BigDecimal("-400.00"));
    }

    private InvoiceResponse createInvoice(
        Fixture fixture,
        IncomeFixture income,
        BigDecimal firstAllocation,
        BigDecimal secondAllocation
    ) {
        return invoiceService.create(
            fixture.entry().getId(),
            request(
                income,
                List.of(
                    new InvoiceAllocationRequest(income.firstProjectId(), firstAllocation),
                    new InvoiceAllocationRequest(income.secondProjectId(), secondAllocation)
                )
            )
        );
    }

    private CreateInvoiceRequest request(
        IncomeFixture income,
        List<InvoiceAllocationRequest> allocations
    ) {
        return new CreateInvoiceRequest(
            "033001900111",
            "INV-2026-000123",
            income.contractId(),
            LocalDate.of(2026, 12, 15),
            null,
            new BigDecimal("1130.00"),
            new BigDecimal("130.00"),
            new BigDecimal("1000.00"),
            allocations
        );
    }

    private IncomeFixture activeIncomeContract(Fixture fixture) {
        var first = project(fixture, "项目一");
        var second = project(fixture, "项目二");
        var contract = contractService.create(
            fixture.entry().getId(),
            new CreateContractRequest(
                "收入合同",
                "EXT-INV-2026-001",
                ContractType.INCOME,
                fixture.customer().getId(),
                fixture.department().getId(),
                new BigDecimal("1130.00"),
                new BigDecimal("130.00"),
                new BigDecimal("1000.00"),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 12, 1),
                List.of(
                    new ProjectAllocationRequest(
                        first.id(),
                        new BigDecimal("0.600000")
                    ),
                    new ProjectAllocationRequest(
                        second.id(),
                        new BigDecimal("0.400000")
                    )
                )
            )
        ).contract();
        var active = contractService.activate(
            fixture.head().getId(),
            contract.id(),
            new ContractVersionRequest(contract.version())
        );
        return new IncomeFixture(active.id(), first.id(), second.id());
    }

    private ProjectResponse project(Fixture fixture, String name) {
        return startProject(fixture, rawProject(fixture, name));
    }

    private ProjectResponse rawProject(Fixture fixture, String name) {
        return rawProject(fixture, fixture.entry(), fixture.department(), name);
    }

    private ProjectResponse projectFor(
        Fixture fixture,
        UserAccount actor,
        Department department,
        String name
    ) {
        return startProject(
            fixture,
            projectService.create(
                actor.getId(),
                new CreateProjectRequest(
                    name,
                    null,
                    department.getId(),
                    actor.getId(),
                    "R_AND_D",
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2027, 12, 31)
                )
            ),
            actor
        );
    }

    private ProjectResponse rawProject(
        Fixture fixture,
        UserAccount actor,
        Department department,
        String name
    ) {
        return projectService.create(
            actor.getId(),
            new CreateProjectRequest(
                name,
                null,
                department.getId(),
                actor.getId(),
                "R_AND_D",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2027, 12, 31)
            )
        );
    }

    private ProjectResponse startProject(Fixture fixture, ProjectResponse project) {
        return startProject(fixture, project, fixture.entry());
    }

    private ProjectResponse startProject(
        Fixture fixture,
        ProjectResponse project,
        UserAccount actor
    ) {
        return projectService.changeStatus(
            actor.getId(),
            project.id(),
            new ChangeProjectStatusRequest(
                ProjectStatus.IN_PROGRESS,
                LocalDate.of(2026, 12, 1),
                project.version()
            )
        );
    }

    private Fixture fixture() {
        Department department = department("RD", "研发部");
        Department otherDepartment = department("OPS", "运营部");
        UserAccount entry = user("entry", department, BusinessRole.BUSINESS_ENTRY);
        UserAccount head = user("head", department, BusinessRole.DEPARTMENT_HEAD);
        UserAccount outsider = user(
            "outsider",
            otherDepartment,
            BusinessRole.BUSINESS_ENTRY
        );
        UserAccount admin = businessAdmin("admin", department);
        Counterparty customer = new Counterparty();
        customer.setCode("CUSTOMER-INV");
        customer.setName("测试客户");
        customer.setPartyType(CounterpartyType.CUSTOMER);
        customer = counterpartyRepository.saveAndFlush(customer);
        return new Fixture(
            department,
            otherDepartment,
            entry,
            head,
            outsider,
            admin,
            customer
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

    private UserAccount businessAdmin(String username, Department department) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setDisplayName(username);
        user.setPasswordHash(passwordEncoder.encode("Secret12345!"));
        user.setMustChangePassword(false);
        user.replaceDepartmentMemberships(List.of(department), department.getId());
        BusinessRoleAssignment assignment = new BusinessRoleAssignment();
        assignment.setRole(BusinessRole.BUSINESS_ADMIN);
        assignment.setDepartment(null);
        user.replaceBusinessRoles(Set.of(assignment));
        return userRepository.saveAndFlush(user);
    }

    private record Fixture(
        Department department,
        Department otherDepartment,
        UserAccount entry,
        UserAccount head,
        UserAccount outsider,
        UserAccount admin,
        Counterparty customer
    ) {
    }

    private record IncomeFixture(
        Long contractId,
        Long firstProjectId,
        Long secondProjectId
    ) {
    }
}
