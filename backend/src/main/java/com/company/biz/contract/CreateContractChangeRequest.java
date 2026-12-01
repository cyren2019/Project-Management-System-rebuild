package com.company.biz.contract;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record CreateContractChangeRequest(
    @NotNull(message = "请输入含税金额变化")
    BigDecimal amountGrossDelta,
    @NotNull(message = "请输入税额变化")
    BigDecimal amountTaxDelta,
    @NotNull(message = "请输入不含税金额变化")
    BigDecimal amountNetDelta,
    @NotBlank(message = "请填写变更原因")
    String reason,
    List<@Valid ProjectAllocationRequest> projectAllocations
) {
}
