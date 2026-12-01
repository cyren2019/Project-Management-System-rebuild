package com.company.biz.contract;

import jakarta.validation.constraints.NotBlank;

public record RejectContractChangeRequest(
    @NotBlank(message = "请填写拒绝原因")
    String reason
) {
}
