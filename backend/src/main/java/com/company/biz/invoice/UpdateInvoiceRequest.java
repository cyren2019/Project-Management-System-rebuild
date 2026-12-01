package com.company.biz.invoice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record UpdateInvoiceRequest(
    @NotBlank(message = "发票代码不能为空")
    @Size(max = 64, message = "发票代码不能超过 64 个字符")
    String invoiceCode,
    @NotBlank(message = "发票号码不能为空")
    @Size(max = 64, message = "发票号码不能超过 64 个字符")
    String invoiceNo,
    @NotNull(message = "收入合同不能为空")
    Long contractId,
    @NotNull(message = "开票日期不能为空")
    LocalDate invoiceDate,
    LocalDate periodMonth,
    @NotNull(message = "含税金额不能为空")
    BigDecimal amountGross,
    @NotNull(message = "税额不能为空")
    BigDecimal amountTax,
    @NotNull(message = "不含税金额不能为空")
    BigDecimal amountNet,
    @NotEmpty(message = "发票至少需要一个项目分配")
    List<@Valid InvoiceAllocationRequest> allocations,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
