package com.company.biz.invoice;

import com.company.biz.contract.ContractStatus;
import com.company.biz.contract.ContractType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record InvoiceResponse(
    Long id,
    String code,
    String invoiceCode,
    String invoiceNo,
    InvoiceKind kind,
    InvoiceStatus status,
    ContractRef contract,
    OriginalInvoiceRef originalInvoice,
    LocalDate invoiceDate,
    LocalDate periodMonth,
    boolean amountsVisible,
    MoneyView amounts,
    List<AllocationView> allocations,
    UserRef confirmedBy,
    Instant confirmedAt,
    UserRef voidedBy,
    Instant voidedAt,
    String voidReason,
    int version,
    Instant createdAt,
    Instant updatedAt
) {

    public record ContractRef(
        Long id,
        String code,
        String name,
        ContractType type,
        ContractStatus status,
        DepartmentRef department,
        CounterpartyRef counterparty
    ) {
    }

    public record CounterpartyRef(Long id, String code, String name) {
    }

    public record DepartmentRef(Long id, String code, String name) {
    }

    public record OriginalInvoiceRef(
        Long id,
        String code,
        String invoiceCode,
        String invoiceNo,
        InvoiceKind kind,
        InvoiceStatus status
    ) {
    }

    public record MoneyView(BigDecimal gross, BigDecimal tax, BigDecimal net) {
    }

    public record AllocationView(
        Long id,
        Long projectId,
        String projectCode,
        String projectName,
        DepartmentRef accountingDepartment,
        BigDecimal allocatedNetAmount
    ) {
    }

    public record UserRef(Long id, String displayName) {
    }
}
