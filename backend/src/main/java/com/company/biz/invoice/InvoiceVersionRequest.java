package com.company.biz.invoice;

import jakarta.validation.constraints.NotNull;

public record InvoiceVersionRequest(
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
