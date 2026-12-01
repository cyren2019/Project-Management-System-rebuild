package com.company.biz.invoice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VoidInvoiceRequest(
    @NotBlank(message = "作废原因不能为空")
    @Size(max = 1000, message = "作废原因不能超过 1000 个字符")
    String reason,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
