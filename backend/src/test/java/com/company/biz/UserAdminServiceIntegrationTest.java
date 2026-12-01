package com.company.biz;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.company.biz.audit.AuditRecordRepository;
import com.company.biz.common.ApiException;
import com.company.biz.counterparty.CounterpartyRepository;
import com.company.biz.contract.ContractChangeRepository;
import com.company.biz.contract.ContractProjectRepository;
import com.company.biz.contract.ContractRepository;
import com.company.biz.department.CreateDepartmentRequest;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.department.DepartmentService;
import com.company.biz.invoice.InvoiceProjectAllocationRepository;
import com.company.biz.invoice.InvoiceRepository;
import com.company.biz.project.BusinessProjectRepository;
import com.company.biz.project.ProjectDepartmentChangeRepository;
import com.company.biz.project.ProjectTypeRepository;
import com.company.biz.user.BusinessRole;
import com.company.biz.user.CreateUserRequest;
import com.company.biz.user.UserAccessRequest;
import com.company.biz.user.UserAccountRepository;
import com.company.biz.user.UserAdminService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class UserAdminServiceIntegrationTest {

    @Autowired
    private UserAdminService userAdminService;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private AuditRecordRepository auditRepository;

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
    private ProjectDepartmentChangeRepository projectDepartmentChangeRepository;

    @Autowired
    private BusinessProjectRepository projectRepository;

    @Autowired
    private ProjectTypeRepository projectTypeRepository;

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
        projectDepartmentChangeRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        projectTypeRepository.deleteAll();
    }

    @Test
    void departmentRolesRequireAnAuthorizedDepartmentAndOnePrimaryDepartment() {
        var admin = userAdminService.create(
            1L,
            new CreateUserRequest("operator", "操作员", "Secret12345!", false)
        );
        var department = departmentService.create(
            1L,
            new CreateDepartmentRequest("FIN", "财务部")
        );

        assertThatThrownBy(() -> userAdminService.updateAccess(
            1L,
            admin.id(),
            new UserAccessRequest(
                false,
                List.of(new UserAccessRequest.DepartmentMembershipInput(department.id(), false)),
                List.of(),
                admin.version()
            )
        ))
            .isInstanceOf(ApiException.class)
            .hasMessage("存在部门成员关系时必须指定一个主部门");

        var updated = userAdminService.updateAccess(
            1L,
            admin.id(),
            new UserAccessRequest(
                false,
                List.of(new UserAccessRequest.DepartmentMembershipInput(department.id(), true)),
                List.of(new UserAccessRequest.BusinessRoleInput(
                    BusinessRole.DEPARTMENT_HEAD,
                    department.id()
                )),
                admin.version()
            )
        );

        org.assertj.core.api.Assertions.assertThat(updated.departments()).hasSize(1);
        org.assertj.core.api.Assertions.assertThat(updated.businessRoles()).hasSize(1);
    }
}
