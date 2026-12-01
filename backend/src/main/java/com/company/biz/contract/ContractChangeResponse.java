package com.company.biz.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ContractChangeResponse(
    Long id,
    String changeNo,
    BigDecimal amountGrossDelta,
    BigDecimal amountTaxDelta,
    BigDecimal amountNetDelta,
    String reason,
    ContractChangeStatus status,
    String approvedByName,
    Instant approvedAt,
    String rejectedByName,
    Instant rejectedAt,
    String rejectionReason,
    int version,
    Instant createdAt,
    List<ContractResponse.ProjectAllocation> projectAllocations
) {
}
