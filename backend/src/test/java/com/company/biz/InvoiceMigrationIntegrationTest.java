package com.company.biz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class InvoiceMigrationIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void v4MigrationCreatesInvoiceConstraintsAndSequence() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
            POSTGRES.getJdbcUrl(),
            POSTGRES.getUsername(),
            POSTGRES.getPassword()
        );
        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()
            .migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        assertThat(jdbc.queryForObject(
            "select count(*) from flyway_schema_history "
                + "where version = '4' and success = true",
            Integer.class
        )).isEqualTo(1);

        jdbc.update(
            "insert into departments(code, name) values ('MIG-DEPT', 'Migration department')"
        );
        jdbc.update(
            "insert into users(username, password_hash, display_name) "
                + "values ('migration-user', 'hash', 'Migration user')"
        );
        jdbc.update(
            "insert into counterparties(code, name, party_type) "
                + "values ('MIG-CUSTOMER', 'Migration customer', 'CUSTOMER')"
        );
        Long departmentId = id(jdbc, "departments", "code", "MIG-DEPT");
        Long userId = id(jdbc, "users", "username", "migration-user");
        Long counterpartyId = id(jdbc, "counterparties", "code", "MIG-CUSTOMER");
        jdbc.update(
            "insert into projects("
                + "code, name, department_id, owner_id, project_type_code, "
                + "status, planned_start_date, planned_end_date"
                + ") values (?, ?, ?, ?, 'R_AND_D', 'IN_PROGRESS', "
                + "DATE '2026-01-01', DATE '2026-12-31')",
            "MIG-PROJECT",
            "Migration project",
            departmentId,
            userId
        );
        Long projectId = id(jdbc, "projects", "code", "MIG-PROJECT");
        jdbc.update(
            "insert into contracts("
                + "code, name, contract_type, counterparty_id, department_id, status, "
                + "amount_gross, amount_tax, amount_net"
                + ") values (?, ?, 'INCOME', ?, ?, 'ACTIVE', 1130.00, 130.00, 1000.00)",
            "MIG-CONTRACT",
            "Migration contract",
            counterpartyId,
            departmentId
        );
        Long contractId = id(jdbc, "contracts", "code", "MIG-CONTRACT");

        jdbc.update(
            "insert into invoices("
                + "code, invoice_code, invoice_no, kind, status, contract_id, "
                + "invoice_date, period_month, amount_gross, amount_tax, amount_net"
                + ") values (?, ?, ?, 'NORMAL', 'DRAFT', ?, DATE '2026-12-15', "
                + "DATE '2026-12-01', 1130.00, 130.00, 1000.00)",
            "INV-MIG-1",
            "MIG-CODE",
            "MIG-NO",
            contractId
        );
        Long invoiceId = id(jdbc, "invoices", "code", "INV-MIG-1");
        jdbc.update(
            "insert into invoice_project_allocations("
                + "invoice_id, project_id, accounting_department_id, allocated_net_amount"
                + ") values (?, ?, ?, 1000.00)",
            invoiceId,
            projectId,
            departmentId
        );

        assertThat(jdbc.queryForObject("select nextval('invoice_code_seq')", Long.class))
            .isEqualTo(1L);
        assertThat(jdbc.queryForObject("select nextval('invoice_code_seq')", Long.class))
            .isEqualTo(2L);

        assertSqlRejected(jdbc,
            "insert into invoices("
                + "code, invoice_code, invoice_no, kind, status, contract_id, "
                + "original_invoice_id, invoice_date, period_month, "
                + "amount_gross, amount_tax, amount_net, confirmed_at"
                + ") values ('INV-MIG-RED', 'MIG-RED', 'MIG-RED', 'RED', 'CONFIRMED', ?, ?, "
                + "DATE '2026-12-15', DATE '2026-12-01', 113.00, 13.00, 100.00, ?)",
            contractId,
            invoiceId,
            OffsetDateTime.now(ZoneOffset.UTC)
        );
        assertSqlRejected(jdbc,
            "insert into invoices("
                + "code, invoice_code, invoice_no, kind, status, contract_id, "
                + "invoice_date, period_month, amount_gross, amount_tax, amount_net"
                + ") values ('INV-MIG-DATE', 'MIG-DATE', 'MIG-DATE', 'NORMAL', 'DRAFT', ?, "
                + "DATE '2026-12-15', DATE '2026-12-15', 113.00, 13.00, 100.00)",
            contractId
        );
        assertSqlRejected(jdbc,
            "insert into invoices("
                + "code, invoice_code, invoice_no, kind, status, contract_id, "
                + "invoice_date, period_month, amount_gross, amount_tax, amount_net"
                + ") values ('INV-MIG-SUM', 'MIG-SUM', 'MIG-SUM', 'NORMAL', 'DRAFT', ?, "
                + "DATE '2026-12-15', DATE '2026-12-01', 112.00, 13.00, 100.00)",
            contractId
        );
        assertSqlRejected(jdbc,
            "insert into invoices("
                + "code, invoice_code, invoice_no, kind, status, contract_id, "
                + "invoice_date, period_month, amount_gross, amount_tax, amount_net"
                + ") values ('INV-MIG-2', 'MIG-CODE', 'MIG-NO', 'NORMAL', 'DRAFT', ?, "
                + "DATE '2026-12-16', DATE '2026-12-01', 113.00, 13.00, 100.00)",
            contractId
        );
        assertSqlRejected(jdbc,
            "insert into invoice_project_allocations("
                + "invoice_id, project_id, accounting_department_id, allocated_net_amount"
                + ") values (?, ?, ?, 0.00)",
            invoiceId,
            projectId,
            departmentId
        );
    }

    private Long id(JdbcTemplate jdbc, String table, String column, String value) {
        return jdbc.queryForObject(
            "select id from " + table + " where " + column + " = ?",
            Long.class,
            value
        );
    }

    private void assertSqlRejected(JdbcTemplate jdbc, String sql, Object... arguments) {
        assertThatThrownBy(() -> jdbc.update(sql, arguments))
            .isInstanceOf(DataAccessException.class);
    }
}
