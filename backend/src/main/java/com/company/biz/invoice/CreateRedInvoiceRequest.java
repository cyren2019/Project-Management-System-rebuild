package com.company.biz.invoice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Red-invoice identity, timing, amount, and allocation overrides.
 *
 * <p>The request body may be omitted, or all custom fields may be omitted, to
 * create a full red invoice from the original invoice snapshot. A partial red
 * invoice must provide all three negative amounts, a non-empty allocation list,
 * and a reason. Invoice code and number are intentionally not copied because
 * the original pair is globally unique.</p>
 */
public record CreateRedInvoiceRequest(
    @Size(max = 64, message = "发票代码不能超过 64 个字符")
    String invoiceCode,
    @Size(max = 64, message = "发票号码不能超过 64 个字符")
    String invoiceNo,
    LocalDate invoiceDate,
    LocalDate periodMonth,
    BigDecimal amountGross,
    BigDecimal amountTax,
    BigDecimal amountNet,
    List<@Valid InvoiceAllocationRequest> allocations,
    @Size(max = 1000, message = "红字原因不能超过 1000 个字符")
    String reason
) {
}
