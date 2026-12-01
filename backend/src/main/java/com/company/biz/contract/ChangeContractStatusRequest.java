package com.company.biz.contract;

import jakarta.validation.constraints.NotNull;

public record ChangeContractStatusRequest(
    @NotNull(message = "请选择目标状态")
    ContractStatus status,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
