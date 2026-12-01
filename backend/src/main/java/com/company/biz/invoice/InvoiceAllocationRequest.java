package com.company.biz.invoice;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record InvoiceAllocationRequest(
    @NotNull(message = "项目不能为空")
    Long projectId,
    @NotNull(message = "项目分配金额不能为空")
    BigDecimal allocatedNetAmount
) {
}
