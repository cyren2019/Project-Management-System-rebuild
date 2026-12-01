package com.company.biz.contract;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateContractRequest(
    @NotBlank(message = "请输入合同名称")
    @Size(max = 300, message = "合同名称不能超过 300 字")
    String name,
    @Size(max = 100, message = "外部合同编号不能超过 100 字")
    String externalContractNo,
    @NotNull(message = "请选择合同类型")
    ContractType contractType,
    @NotNull(message = "请选择往来单位")
    Long counterpartyId,
    @NotNull(message = "请选择合同部门")
    Long departmentId,
    @NotNull(message = "请输入含税金额")
    @DecimalMin(value = "0.00", message = "含税金额不能为负")
    BigDecimal amountGross,
    @NotNull(message = "请输入税额")
    @DecimalMin(value = "0.00", message = "税额不能为负")
    BigDecimal amountTax,
    @NotNull(message = "请输入不含税金额")
    @DecimalMin(value = "0.00", message = "不含税金额不能为负")
    BigDecimal amountNet,
    LocalDate signDate,
    LocalDate startDate,
    LocalDate endDate,
    List<@Valid ProjectAllocationRequest> projectAllocations
) {
}
