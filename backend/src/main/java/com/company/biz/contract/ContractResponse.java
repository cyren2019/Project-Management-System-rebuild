package com.company.biz.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ContractResponse(
    Long id,
    String code,
    String externalContractNo,
    String name,
    ContractType contractType,
    CounterpartyRef counterparty,
    DepartmentRef department,
    ContractStatus status,
    MoneyView baseAmount,
    MoneyView currentAmount,
    LocalDate signDate,
    LocalDate startDate,
    LocalDate endDate,
    UserRef approvedBy,
    Instant approvedAt,
    int version,
    Instant createdAt,
    List<ProjectAllocation> projectAllocations
) {

    public record CounterpartyRef(Long id, String code, String name) {
    }

    public record DepartmentRef(Long id, String code, String name) {
    }

    public record UserRef(Long id, String displayName) {
    }

    public record MoneyView(BigDecimal gross, BigDecimal tax, BigDecimal net) {
    }

    public record ProjectAllocation(
        Long projectId,
        String projectCode,
        String projectName,
        BigDecimal allocationRatio
    ) {
    }
}
