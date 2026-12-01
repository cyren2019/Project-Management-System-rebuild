package com.company.biz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.company.biz.audit.AuditRecordRepository;
import com.company.biz.counterparty.CounterpartyRepository;
import com.company.biz.contract.ContractChangeRepository;
import com.company.biz.contract.ContractProjectRepository;
import com.company.biz.contract.ContractRepository;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.invoice.InvoiceProjectAllocationRepository;
import com.company.biz.invoice.InvoiceRepository;
import com.company.biz.project.BusinessProjectRepository;
import com.company.biz.project.ProjectDepartmentChangeRepository;
import com.company.biz.project.ProjectTypeRepository;
import com.company.biz.user.BusinessRole;
import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndPermissionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
        projectDepartmentChangeRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();
        projectTypeRepository.deleteAll();
    }

    @Test
    void loginCreatesSessionAndReturnsCurrentUser() throws Exception {
        createUser("admin", "Secret12345!", true, false);

        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        MockHttpSession session = login("admin", "Secret12345!");

        mockMvc.perform(get("/api/auth/me").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("admin"))
            .andExpect(jsonPath("$.systemAdmin").value(true))
            .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void initialPasswordMustBeChangedBeforeBusinessEndpoints() throws Exception {
        createUser("first-login", "Secret12345!", false, true);
        MockHttpSession session = login("first-login", "Secret12345!");

        mockMvc.perform(get("/api/departments").session(session))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void systemAdminCanCreateDepartmentButBusinessEntryCannotManageUsers() throws Exception {
        createUser("admin", "Secret12345!", true, false);
        MockHttpSession adminSession = login("admin", "Secret12345!");

        mockMvc.perform(
            post("/api/departments")
                .session(adminSession)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"code":"RD","name":"研发部"}
                    """)
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("RD"));

        UserAccount entry = createUser("entry", "Secret12345!", false, false);
        BusinessRoleAssignment role = new BusinessRoleAssignment();
        role.setUser(entry);
        role.setRole(BusinessRole.BUSINESS_ENTRY);
        role.setDepartment(departmentRepository.findByCode("RD").orElseThrow());
        entry.replaceBusinessRoles(java.util.Set.of(role));
        userRepository.save(entry);
        MockHttpSession entrySession = login("entry", "Secret12345!");

        mockMvc.perform(get("/api/admin/users").session(entrySession))
            .andExpect(status().isForbidden());
    }

    @Test
    void fiveFailuresLockTheAccount() throws Exception {
        createUser("locked", "Secret12345!", false, true);

        for (int attempt = 0; attempt < 5; attempt++) {
            loginExpectingFailure("locked", "WrongPassword!");
        }

        mockMvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"locked","password":"Secret12345!"}
                    """)
        )
            .andExpect(status().isLocked())
            .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void passwordChangeInvalidatesSessionAndRecordsAudit() throws Exception {
        createUser("admin", "Secret12345!", true, true);
        MockHttpSession session = login("admin", "Secret12345!");

        mockMvc.perform(
            put("/api/auth/password")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"currentPassword":"Secret12345!","newPassword":"Another12345!"}
                    """)
        )
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(session))
            .andExpect(status().isUnauthorized());
        assertThat(auditRepository.findAll())
            .anyMatch(record -> record.getAction().equals("PASSWORD_CHANGED"));

        login("admin", "Another12345!");
    }

    private UserAccount createUser(
        String username,
        String password,
        boolean systemAdmin,
        boolean mustChangePassword
    ) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setDisplayName(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setSystemAdmin(systemAdmin);
        user.setMustChangePassword(mustChangePassword);
        return userRepository.saveAndFlush(user);
    }

    private MockHttpSession login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"%s","password":"%s"}
                    """.formatted(username, password))
        )
            .andExpect(status().isOk())
            .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private void loginExpectingFailure(String username, String password) throws Exception {
        mockMvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"username":"%s","password":"%s"}
                    """.formatted(username, password))
        )
            .andExpect(status().isUnauthorized());
    }
}
