package com.company.biz.contract;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ProjectAllocationsRequest(
    @NotNull(message = "缺少项目分配列表")
    List<@Valid ProjectAllocationRequest> allocations
) {
}
