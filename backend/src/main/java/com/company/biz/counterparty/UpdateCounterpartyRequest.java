package com.company.biz.counterparty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCounterpartyRequest(
    @NotBlank(message = "请输入往来单位名称")
    @Size(max = 200, message = "往来单位名称不能超过 200 字")
    String name,
    @NotNull(message = "请选择往来单位类型")
    CounterpartyType partyType,
    @Size(max = 64, message = "税号不能超过 64 字")
    String taxNumber,
    @Size(max = 100, message = "联系人不能超过 100 字")
    String contactName,
    @Size(max = 50, message = "联系电话不能超过 50 字")
    String phone,
    @NotNull(message = "请选择状态")
    CounterpartyStatus status,
    @NotNull(message = "缺少版本号")
    Integer version
) {
}
