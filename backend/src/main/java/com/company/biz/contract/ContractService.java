package com.company.biz.contract;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import com.company.biz.common.PageResponse;
import com.company.biz.counterparty.Counterparty;
import com.company.biz.counterparty.CounterpartyRepository;
import com.company.biz.counterparty.CounterpartyStatus;
import com.company.biz.counterparty.CounterpartyType;
import com.company.biz.department.Department;
import com.company.biz.department.DepartmentRepository;
import com.company.biz.project.BusinessProject;
import com.company.biz.project.BusinessProjectRepository;
import com.company.biz.security.BusinessAccessService;
import com.company.biz.user.UserAccount;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContractService {

    private final ContractRepository contractRepository;
    private final ContractProjectRepository contractProjectRepository;
    private final ContractChangeRepository contractChangeRepository;
    private final CounterpartyRepository counterpartyRepository;
    private final DepartmentRepository departmentRepository;
    private final BusinessProjectRepository projectRepository;
    private final BusinessAccessService accessService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public ContractService(
        ContractRepository contractRepository,
        ContractProjectRepository contractProjectRepository,
        ContractChangeRepository contractChangeRepository,
        CounterpartyRepository counterpartyRepository,
        DepartmentRepository departmentRepository,
        BusinessProjectRepository projectRepository,
        BusinessAccessService accessService,
        AuditService auditService,
        JdbcTemplate jdbcTemplate
    ) {
        this.contractRepository = contractRepository;
        this.contractProjectRepository = contractProjectRepository;
        this.contractChangeRepository = contractChangeRepository;
        this.counterpartyRepository = counterpartyRepository;
        this.departmentRepository = departmentRepository;
        this.projectRepository = projectRepository;
        this.accessService = accessService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<ContractResponse> list(
        Long userId,
        String keyword,
        Long departmentId,
        ContractType contractType,
        ContractStatus status,
        int page,
        int size
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        if (departmentId != null) {
            accessService.requireRead(actor, departmentId);
        }
        boolean allDepartments = accessService.isBusinessAdmin(actor) || accessService.isGlobalViewer(actor);
        Set<Long> visibleDepartmentIds = accessService.visibleDepartmentIds(actor);
        Specification<Contract> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String value = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(builder.or(
                    builder.like(builder.lower(root.get("name")), value),
                    builder.like(builder.lower(root.get("code")), value),
                    builder.like(builder.lower(root.get("externalContractNo")), value)
                ));
            }
            if (departmentId != null) {
                predicates.add(builder.equal(root.get("department").get("id"), departmentId));
            } else if (!allDepartments) {
                predicates.add(visibleDepartmentIds.isEmpty()
                    ? builder.disjunction()
                    : root.get("department").get("id").in(visibleDepartmentIds));
            }
            if (contractType != null) {
                predicates.add(builder.equal(root.get("contractType"), contractType));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };

        int pageNumber = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 200);
        Page<Contract> contracts = contractRepository.findAll(
            specification,
            PageRequest.of(pageNumber - 1, pageSize, Sort.by("createdAt").descending())
        );
        List<ContractResponse> content = contracts.getContent().stream()
            .map(contract -> toResponse(contract, contractChangeRepository.findByContractIdOrderByCreatedAtDesc(contract.getId())))
            .toList();
        return new PageResponse<>(content, contracts.getTotalElements(), pageNumber, pageSize);
    }

    @Transactional(readOnly = true)
    public ContractDetailResponse get(Long userId, Long contractId) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireRead(actor, contract.getDepartment().getId());
        List<ContractChange> changes = contractChangeRepository.findByContractIdOrderByCreatedAtDesc(contractId);
        return new ContractDetailResponse(
            toResponse(contract, changes),
            changes.stream().map(this::toChangeResponse).toList()
        );
    }

    @Transactional
    public ContractDetailResponse create(Long userId, CreateContractRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        accessService.requireWrite(actor, request.departmentId());
        Department department = requireActiveDepartment(request.departmentId());
        Counterparty counterparty = requireCounterparty(request.counterpartyId(), request.contractType());
        validateAmounts(request.amountGross(), request.amountTax(), request.amountNet());
        validateDates(request.startDate(), request.endDate());
        validateExternalNumber(request.externalContractNo(), null);

        Contract contract = new Contract();
        contract.setCode(nextContractCode());
        contract.setExternalContractNo(trimToNull(request.externalContractNo()));
        contract.setName(request.name().trim());
        contract.setContractType(request.contractType());
        contract.setCounterparty(counterparty);
        contract.setDepartment(department);
        contract.setAmountGross(scale(request.amountGross()));
        contract.setAmountTax(scale(request.amountTax()));
        contract.setAmountNet(scale(request.amountNet()));
        contract.setSignDate(request.signDate());
        contract.setStartDate(request.startDate());
        contract.setEndDate(request.endDate());
        contract.setCreatedBy(userId);
        contract = contractRepository.save(contract);
        replaceProjectRelations(actor, contract, request.projectAllocations());

        ContractDetailResponse response = new ContractDetailResponse(
            toResponse(contract, List.of()),
            List.of()
        );
        auditService.record(userId, "CONTRACT_CREATED", "CONTRACT", contract.getId(), null, response.contract(), null);
        return response;
    }

    @Transactional
    public ContractResponse updateDraft(Long userId, Long contractId, UpdateContractRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireWrite(actor, contract.getDepartment().getId());
        requireVersion(contract, request.version());
        requireStatus(contract, ContractStatus.DRAFT, "只有合同草稿可以编辑基础信息");
        Counterparty counterparty = requireCounterparty(request.counterpartyId(), contract.getContractType());
        validateAmounts(request.amountGross(), request.amountTax(), request.amountNet());
        validateDates(request.startDate(), request.endDate());
        validateExternalNumber(request.externalContractNo(), contractId);

        ContractResponse before = toResponse(contract, List.of());
        contract.setExternalContractNo(trimToNull(request.externalContractNo()));
        contract.setName(request.name().trim());
        contract.setCounterparty(counterparty);
        contract.setAmountGross(scale(request.amountGross()));
        contract.setAmountTax(scale(request.amountTax()));
        contract.setAmountNet(scale(request.amountNet()));
        contract.setSignDate(request.signDate());
        contract.setStartDate(request.startDate());
        contract.setEndDate(request.endDate());
        contract = contractRepository.saveAndFlush(contract);
        replaceProjectRelations(actor, contract, request.projectAllocations());
        ContractResponse after = toResponse(contract, List.of());
        auditService.record(userId, "CONTRACT_UPDATED", "CONTRACT", contractId, before, after, null);
        return after;
    }

    @Transactional
    public ContractResponse updateProjectAllocations(
        Long userId,
        Long contractId,
        ProjectAllocationsRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireWrite(actor, contract.getDepartment().getId());
        requireStatus(contract, ContractStatus.DRAFT, "生效合同的区域变更必须通过合同变更审批");
        replaceProjectRelations(actor, contract, request.allocations());
        ContractResponse response = toResponse(contract, List.of());
        auditService.record(userId, "CONTRACT_PROJECTS_UPDATED", "CONTRACT", contractId, null, response, null);
        return response;
    }

    @Transactional
    public ContractResponse activate(Long userId, Long contractId, ContractVersionRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireApprove(actor, contract.getDepartment().getId());
        requireVersion(contract, request.version());
        requireStatus(contract, ContractStatus.DRAFT, "只有合同草稿可以生效");
        if (contract.getSignDate() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SIGN_DATE_REQUIRED", "合同生效前必须填写签订日期");
        }
        validateActiveProjectRatios(contract);
        ContractResponse before = toResponse(contract, List.of());
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setApprovedBy(actor);
        contract.setApprovedAt(Instant.now());
        contract = contractRepository.saveAndFlush(contract);
        ContractResponse after = toResponse(contract, List.of());
        auditService.record(userId, "CONTRACT_ACTIVATED", "CONTRACT", contractId, before, after, null);
        return after;
    }

    @Transactional
    public ContractResponse changeStatus(
        Long userId,
        Long contractId,
        ChangeContractStatusRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireWrite(actor, contract.getDepartment().getId());
        requireVersion(contract, request.version());
        if (request.status() == ContractStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "USE_ACTIVATION_ACTION", "合同生效必须使用审批动作");
        }
        boolean voidingDraft = request.status() == ContractStatus.VOID
            && contract.getStatus() == ContractStatus.DRAFT;
        boolean endingActive = (request.status() == ContractStatus.COMPLETED
            || request.status() == ContractStatus.TERMINATED)
            && contract.getStatus() == ContractStatus.ACTIVE;
        if (!voidingDraft && !endingActive) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_CONTRACT_STATUS_TRANSITION", "合同状态流转不合法");
        }
        if (endingActive) {
            accessService.requireApprove(actor, contract.getDepartment().getId());
        }
        ContractResponse before = toResponse(contract, List.of());
        contract.setStatus(request.status());
        contract = contractRepository.saveAndFlush(contract);
        ContractResponse after = toResponse(contract, List.of());
        auditService.record(userId, "CONTRACT_STATUS_CHANGED", "CONTRACT", contractId, before, after, null);
        return after;
    }

    @Transactional
    public ContractChangeResponse createChange(
        Long userId,
        Long contractId,
        CreateContractChangeRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireWrite(actor, contract.getDepartment().getId());
        requireStatus(contract, ContractStatus.ACTIVE, "只有生效合同可以提交变更");
        validateDelta(request.amountGrossDelta(), request.amountTaxDelta(), request.amountNetDelta());

        ContractChange change = new ContractChange();
        change.setChangeNo(nextChangeCode());
        change.setContract(contract);
        change.setAmountGrossDelta(scale(request.amountGrossDelta()));
        change.setAmountTaxDelta(scale(request.amountTaxDelta()));
        change.setAmountNetDelta(scale(request.amountNetDelta()));
        change.setReason(request.reason().trim());
        change.setCreatedBy(userId);
        if (request.projectAllocations() != null && !request.projectAllocations().isEmpty()) {
            change.replaceProjectAllocations(buildChangeAllocations(actor, request.projectAllocations()));
        }
        change = contractChangeRepository.save(change);
        ContractChangeResponse response = toChangeResponse(change);
        auditService.record(userId, "CONTRACT_CHANGE_CREATED", "CONTRACT_CHANGE", change.getId(), null, response, request.reason().trim());
        return response;
    }

    @Transactional
    public ContractChangeResponse approveChange(
        Long userId,
        Long contractId,
        Long changeId,
        ContractVersionRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireApprove(actor, contract.getDepartment().getId());
        requireStatus(contract, ContractStatus.ACTIVE, "只有生效合同可以审批变更");
        ContractChange change = requireChange(contractId, changeId);
        if (change.getVersion() != request.version()) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "合同变更已被修改，请刷新后重试");
        }
        if (change.getStatus() != ContractChangeStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "CHANGE_NOT_DRAFT", "该合同变更已处理");
        }
        List<ContractChange> changes = contractChangeRepository.findByContractIdOrderByCreatedAtDesc(contractId);
        BigDecimal newGross = currentGross(contract, changes).add(change.getAmountGrossDelta());
        BigDecimal newTax = currentTax(contract, changes).add(change.getAmountTaxDelta());
        BigDecimal newNet = currentNet(contract, changes).add(change.getAmountNetDelta());
        if (newGross.signum() < 0 || newTax.signum() < 0 || newNet.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CONTRACT_AMOUNT_NEGATIVE", "变更后合同金额不能为负");
        }
        if (newGross.compareTo(newNet.add(newTax)) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CONTRACT_AMOUNT_MISMATCH", "变更后含税金额必须等于不含税金额加税额");
        }
        ContractChangeResponse before = toChangeResponse(change);
        if (!change.getProjectAllocations().isEmpty()) {
            Set<ContractProjectRelation> relations = new LinkedHashSet<>();
            for (ContractChangeProject allocation : change.getProjectAllocations()) {
                ContractProjectRelation relation = new ContractProjectRelation();
                relation.setContract(contract);
                relation.setProject(allocation.getProject());
                relation.setAllocationRatio(allocation.getAllocationRatio());
                relations.add(relation);
            }
            validateRatios(contract.getContractType(), relations);
            contractProjectRepository.deleteByContractId(contractId);
            contractProjectRepository.flush();
            contractProjectRepository.saveAll(relations);
        }
        change.setStatus(ContractChangeStatus.APPROVED);
        change.setApprovedBy(actor);
        change.setApprovedAt(Instant.now());
        change = contractChangeRepository.saveAndFlush(change);
        ContractChangeResponse after = toChangeResponse(change);
        auditService.record(userId, "CONTRACT_CHANGE_APPROVED", "CONTRACT_CHANGE", changeId, before, after, null);
        return after;
    }

    @Transactional
    public ContractChangeResponse rejectChange(
        Long userId,
        Long contractId,
        Long changeId,
        RejectContractChangeRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireContract(contractId);
        accessService.requireApprove(actor, contract.getDepartment().getId());
        ContractChange change = requireChange(contractId, changeId);
        if (change.getStatus() != ContractChangeStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "CHANGE_NOT_DRAFT", "该合同变更已处理");
        }
        ContractChangeResponse before = toChangeResponse(change);
        change.setStatus(ContractChangeStatus.REJECTED);
        change.setRejectedBy(actor);
        change.setRejectedAt(Instant.now());
        change.setRejectionReason(request.reason().trim());
        change = contractChangeRepository.saveAndFlush(change);
        ContractChangeResponse after = toChangeResponse(change);
        auditService.record(userId, "CONTRACT_CHANGE_REJECTED", "CONTRACT_CHANGE", changeId, before, after, request.reason().trim());
        return after;
    }

    private void replaceProjectRelations(
        UserAccount actor,
        Contract contract,
        List<ProjectAllocationRequest> allocations
    ) {
        List<ProjectAllocationRequest> safeAllocations = allocations == null ? List.of() : allocations;
        validateDuplicateProjects(safeAllocations);
        Set<Long> projectIds = new HashSet<>();
        for (ProjectAllocationRequest allocation : safeAllocations) {
            BusinessProject project = projectRepository.findById(allocation.projectId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_NOT_FOUND", "项目不存在"));
            accessService.requireRead(actor, project.getDepartment().getId());
            projectIds.add(project.getId());
        }

        contractProjectRepository.deleteByContractId(contract.getId());
        contractProjectRepository.flush();
        Set<ContractProjectRelation> relations = new LinkedHashSet<>();
        for (ProjectAllocationRequest allocation : safeAllocations) {
            BusinessProject project = projectRepository.findById(allocation.projectId()).orElseThrow();
            ContractProjectRelation relation = new ContractProjectRelation();
            relation.setContract(contract);
            relation.setProject(project);
            relation.setAllocationRatio(scaleRatio(allocation.allocationRatio()));
            relations.add(relation);
        }
        contractProjectRepository.saveAll(relations);
    }

    private Set<ContractChangeProject> buildChangeAllocations(
        UserAccount actor,
        List<ProjectAllocationRequest> allocations
    ) {
        validateDuplicateProjects(allocations);
        Set<ContractChangeProject> result = new LinkedHashSet<>();
        for (ProjectAllocationRequest allocation : allocations) {
            BusinessProject project = projectRepository.findById(allocation.projectId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_NOT_FOUND", "项目不存在"));
            accessService.requireRead(actor, project.getDepartment().getId());
            ContractChangeProject item = new ContractChangeProject();
            item.setProject(project);
            item.setAllocationRatio(scaleRatio(allocation.allocationRatio()));
            result.add(item);
        }
        return result;
    }

    private void validateActiveProjectRatios(Contract contract) {
        List<ContractProjectRelation> relations = contractProjectRepository.findByContractIdOrderByAllocationRatioDesc(contract.getId());
        if (relations.isEmpty()) {
            if (contract.getContractType() == ContractType.INCOME) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_ALLOCATION_REQUIRED", "收入合同生效前必须关联项目");
            }
            return;
        }
        validateRatios(contract.getContractType(), new LinkedHashSet<>(relations));
    }

    private void validateRatios(ContractType type, Set<ContractProjectRelation> relations) {
        if (relations.isEmpty()) {
            if (type == ContractType.INCOME) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_ALLOCATION_REQUIRED", "收入合同必须关联项目");
            }
            return;
        }
        BigDecimal sum = relations.stream()
            .map(ContractProjectRelation::getAllocationRatio)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(BigDecimal.ONE) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PROJECT_RATIO_NOT_100_PERCENT", "生效合同的项目计划比例合计必须为 100%");
        }
    }

    private void validateDuplicateProjects(List<ProjectAllocationRequest> allocations) {
        Set<Long> projectIds = new HashSet<>();
        for (ProjectAllocationRequest allocation : allocations) {
            if (!projectIds.add(allocation.projectId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_PROJECT_ALLOCATION", "同一项目不能重复分配");
            }
        }
    }

    private Counterparty requireCounterparty(Long counterpartyId, ContractType type) {
        Counterparty counterparty = counterpartyRepository.findById(counterpartyId)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "COUNTERPARTY_NOT_FOUND", "往来单位不存在"));
        if (counterparty.getStatus() != CounterpartyStatus.ACTIVE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "COUNTERPARTY_INACTIVE", "往来单位已停用");
        }
        boolean valid = switch (type) {
            case INCOME -> counterparty.getPartyType() == CounterpartyType.CUSTOMER
                || counterparty.getPartyType() == CounterpartyType.BOTH;
            case OUTSOURCING, PROCUREMENT -> counterparty.getPartyType() == CounterpartyType.SUPPLIER
                || counterparty.getPartyType() == CounterpartyType.BOTH;
        };
        if (!valid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "COUNTERPARTY_TYPE_MISMATCH", "往来单位类型与合同类型不匹配");
        }
        return counterparty;
    }

    private Department requireActiveDepartment(Long departmentId) {
        Department department = departmentRepository.findById(departmentId)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "DEPARTMENT_NOT_FOUND", "部门不存在"));
        if (!department.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DEPARTMENT_INACTIVE", "部门已停用");
        }
        return department;
    }

    private void validateAmounts(BigDecimal gross, BigDecimal tax, BigDecimal net) {
        if (gross.signum() < 0 || tax.signum() < 0 || net.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NEGATIVE_AMOUNT", "合同金额不能为负");
        }
        if (gross.compareTo(net.add(tax)) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CONTRACT_AMOUNT_MISMATCH", "含税金额必须等于不含税金额加税额");
        }
    }

    private void validateDelta(BigDecimal gross, BigDecimal tax, BigDecimal net) {
        if (gross.compareTo(net.add(tax)) != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CONTRACT_CHANGE_AMOUNT_MISMATCH", "含税变化额必须等于不含税变化额加税额变化");
        }
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CONTRACT_DATES", "合同结束日期不能早于开始日期");
        }
    }

    private void validateExternalNumber(String externalNo, Long currentContractId) {
        if (externalNo == null || externalNo.isBlank()) {
            return;
        }
        contractRepository.findByExternalContractNoIgnoreCase(externalNo.trim())
            .filter(existing -> !existing.getId().equals(currentContractId))
            .ifPresent(existing -> {
                throw new ApiException(HttpStatus.CONFLICT, "EXTERNAL_CONTRACT_NO_EXISTS", "外部合同编号已存在");
            });
    }

    private void requireVersion(Contract contract, int version) {
        if (contract.getVersion() != version) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "合同已被其他用户修改，请刷新后重试");
        }
    }

    private void requireStatus(Contract contract, ContractStatus expected, String message) {
        if (contract.getStatus() != expected) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_CONTRACT_STATUS", message);
        }
    }

    private Contract requireContract(Long contractId) {
        return contractRepository.findById(contractId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTRACT_NOT_FOUND", "合同不存在"));
    }

    private ContractChange requireChange(Long contractId, Long changeId) {
        return contractChangeRepository.findByIdAndContractId(changeId, contractId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTRACT_CHANGE_NOT_FOUND", "合同变更不存在"));
    }

    private ContractResponse toResponse(Contract contract, List<ContractChange> changes) {
        List<ContractProjectRelation> relations = contractProjectRepository
            .findByContractIdOrderByAllocationRatioDesc(contract.getId());
        BigDecimal currentGross = currentGross(contract, changes);
        BigDecimal currentTax = currentTax(contract, changes);
        BigDecimal currentNet = currentNet(contract, changes);
        return new ContractResponse(
            contract.getId(),
            contract.getCode(),
            contract.getExternalContractNo(),
            contract.getName(),
            contract.getContractType(),
            new ContractResponse.CounterpartyRef(
                contract.getCounterparty().getId(),
                contract.getCounterparty().getCode(),
                contract.getCounterparty().getName()
            ),
            new ContractResponse.DepartmentRef(
                contract.getDepartment().getId(),
                contract.getDepartment().getCode(),
                contract.getDepartment().getName()
            ),
            contract.getStatus(),
            new ContractResponse.MoneyView(
                contract.getAmountGross(),
                contract.getAmountTax(),
                contract.getAmountNet()
            ),
            new ContractResponse.MoneyView(currentGross, currentTax, currentNet),
            contract.getSignDate(),
            contract.getStartDate(),
            contract.getEndDate(),
            contract.getApprovedBy() == null
                ? null
                : new ContractResponse.UserRef(contract.getApprovedBy().getId(), contract.getApprovedBy().getDisplayName()),
            contract.getApprovedAt(),
            contract.getVersion(),
            contract.getCreatedAt(),
            relations.stream()
                .map(relation -> new ContractResponse.ProjectAllocation(
                    relation.getProject().getId(),
                    relation.getProject().getCode(),
                    relation.getProject().getName(),
                    relation.getAllocationRatio()
                ))
                .toList()
        );
    }

    private ContractChangeResponse toChangeResponse(ContractChange change) {
        return new ContractChangeResponse(
            change.getId(),
            change.getChangeNo(),
            change.getAmountGrossDelta(),
            change.getAmountTaxDelta(),
            change.getAmountNetDelta(),
            change.getReason(),
            change.getStatus(),
            change.getApprovedBy() == null ? null : change.getApprovedBy().getDisplayName(),
            change.getApprovedAt(),
            change.getRejectedBy() == null ? null : change.getRejectedBy().getDisplayName(),
            change.getRejectedAt(),
            change.getRejectionReason(),
            change.getVersion(),
            change.getCreatedAt(),
            change.getProjectAllocations().stream()
                .map(allocation -> new ContractResponse.ProjectAllocation(
                    allocation.getProject().getId(),
                    allocation.getProject().getCode(),
                    allocation.getProject().getName(),
                    allocation.getAllocationRatio()
                ))
                .toList()
        );
    }

    private BigDecimal currentGross(Contract contract, List<ContractChange> changes) {
        return approvedDelta(contract.getAmountGross(), changes, ContractChange::getAmountGrossDelta);
    }

    private BigDecimal currentTax(Contract contract, List<ContractChange> changes) {
        return approvedDelta(contract.getAmountTax(), changes, ContractChange::getAmountTaxDelta);
    }

    private BigDecimal currentNet(Contract contract, List<ContractChange> changes) {
        return approvedDelta(contract.getAmountNet(), changes, ContractChange::getAmountNetDelta);
    }

    private BigDecimal approvedDelta(
        BigDecimal base,
        List<ContractChange> changes,
        java.util.function.Function<ContractChange, BigDecimal> extractor
    ) {
        return changes.stream()
            .filter(change -> change.getStatus() == ContractChangeStatus.APPROVED)
            .map(extractor)
            .reduce(base, BigDecimal::add);
    }

    private String nextContractCode() {
        Long sequence = jdbcTemplate.queryForObject("select nextval('contract_code_seq')", Long.class);
        return "CTR-%d-%06d".formatted(LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear(), sequence);
    }

    private String nextChangeCode() {
        Long sequence = jdbcTemplate.queryForObject("select nextval('contract_change_code_seq')", Long.class);
        return "CHG-%d-%06d".formatted(LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear(), sequence);
    }

    private BigDecimal scale(BigDecimal value) {
        return value.setScale(2);
    }

    private BigDecimal scaleRatio(BigDecimal value) {
        return value.setScale(6);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
