package com.company.biz.contract;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ProjectAllocationRequest(
    @NotNull(message = "请选择项目")
    Long projectId,
    @NotNull(message = "请输入计划分配比例")
    @DecimalMin(value = "0.000001", message = "计划分配比例必须大于 0")
    @DecimalMax(value = "1.000000", message = "计划分配比例不能大于 1")
    BigDecimal allocationRatio
) {
}
