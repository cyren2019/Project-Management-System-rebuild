package com.company.biz.contract;

import java.util.List;

public record ContractDetailResponse(
    ContractResponse contract,
    List<ContractChangeResponse> changes
) {
}
