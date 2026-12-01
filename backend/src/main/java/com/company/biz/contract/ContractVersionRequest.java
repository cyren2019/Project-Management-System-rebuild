package com.company.biz.contract;

import jakarta.validation.constraints.NotNull;

public record ContractVersionRequest(
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
