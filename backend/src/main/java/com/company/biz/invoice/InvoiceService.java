package com.company.biz.invoice;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import com.company.biz.common.PageResponse;
import com.company.biz.contract.Contract;
import com.company.biz.contract.ContractProjectRelation;
import com.company.biz.contract.ContractProjectRepository;
import com.company.biz.contract.ContractRepository;
import com.company.biz.contract.ContractStatus;
import com.company.biz.contract.ContractType;
import com.company.biz.department.Department;
import com.company.biz.project.BusinessProject;
import com.company.biz.project.ProjectStatus;
import com.company.biz.security.BusinessAccessService;
import com.company.biz.user.UserAccount;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceProjectAllocationRepository allocationRepository;
    private final ContractRepository contractRepository;
    private final ContractProjectRepository contractProjectRepository;
    private final BusinessAccessService accessService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public InvoiceService(
        InvoiceRepository invoiceRepository,
        InvoiceProjectAllocationRepository allocationRepository,
        ContractRepository contractRepository,
        ContractProjectRepository contractProjectRepository,
        BusinessAccessService accessService,
        AuditService auditService,
        JdbcTemplate jdbcTemplate
    ) {
        this.invoiceRepository = invoiceRepository;
        this.allocationRepository = allocationRepository;
        this.contractRepository = contractRepository;
        this.contractProjectRepository = contractProjectRepository;
        this.accessService = accessService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> list(
        Long userId,
        String keyword,
        Long contractId,
        Long departmentId,
        InvoiceStatus status,
        InvoiceKind kind,
        int page,
        int size
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        if (departmentId != null) {
            accessService.requireRead(actor, departmentId);
        }
        if (contractId != null) {
            requireContract(contractId);
        }

        boolean allDepartments = accessService.isBusinessAdmin(actor)
            || accessService.isGlobalViewer(actor);
        Set<Long> visibleDepartmentIds = accessService.visibleDepartmentIds(actor);
        Specification<Invoice> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String value = "%" + keyword.trim().toLowerCase() + "%";
                Join<Invoice, Contract> contract = root.join("contract", JoinType.INNER);
                Subquery<Long> projectMatch = query.subquery(Long.class);
                Root<Invoice> projectInvoice = projectMatch.correlate(root);
                Join<Invoice, InvoiceProjectAllocation> allocation =
                    projectInvoice.join("allocations", JoinType.INNER);
                Join<InvoiceProjectAllocation, BusinessProject> project =
                    allocation.join("project", JoinType.INNER);
                projectMatch.select(projectInvoice.get("id")).where(builder.or(
                    builder.like(builder.lower(project.get("code")), value),
                    builder.like(builder.lower(project.get("name")), value)
                ));
                predicates.add(builder.or(
                    builder.like(builder.lower(root.get("code")), value),
                    builder.like(builder.lower(root.get("invoiceCode")), value),
                    builder.like(builder.lower(root.get("invoiceNo")), value),
                    builder.like(builder.lower(contract.get("code")), value),
                    builder.like(builder.lower(contract.get("name")), value),
                    builder.exists(projectMatch)
                ));
            }
            if (contractId != null) {
                predicates.add(builder.equal(root.get("contract").get("id"), contractId));
            }
            if (departmentId != null) {
                Subquery<Long> allocationMatch = query.subquery(Long.class);
                Root<Invoice> allocationInvoice = allocationMatch.correlate(root);
                Join<Invoice, InvoiceProjectAllocation> allocation =
                    allocationInvoice.join("allocations", JoinType.INNER);
                allocationMatch.select(allocationInvoice.get("id")).where(builder.equal(
                    allocation.get("accountingDepartment").get("id"),
                    departmentId
                ));
                predicates.add(builder.or(
                    builder.equal(root.get("contract").get("department").get("id"), departmentId),
                    builder.exists(allocationMatch)
                ));
            } else if (!allDepartments) {
                if (visibleDepartmentIds.isEmpty()) {
                    predicates.add(builder.disjunction());
                } else {
                    Subquery<Long> allocationMatch = query.subquery(Long.class);
                    Root<Invoice> allocationInvoice = allocationMatch.correlate(root);
                    Join<Invoice, InvoiceProjectAllocation> allocation =
                        allocationInvoice.join("allocations", JoinType.INNER);
                    allocationMatch.select(allocationInvoice.get("id")).where(
                        allocation.get("accountingDepartment").get("id").in(visibleDepartmentIds)
                    );
                    predicates.add(builder.or(
                        root.get("contract").get("department").get("id").in(visibleDepartmentIds),
                        builder.exists(allocationMatch)
                    ));
                }
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (kind != null) {
                predicates.add(builder.equal(root.get("kind"), kind));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };

        int pageNumber = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 200);
        Page<Invoice> invoices = invoiceRepository.findAll(
            specification,
            PageRequest.of(pageNumber - 1, pageSize, Sort.by("createdAt").descending())
        );
        List<Long> invoiceIds = invoices.getContent().stream().map(Invoice::getId).toList();
        Map<Long, Invoice> detailedInvoices = invoiceIds.isEmpty()
            ? Map.of()
            : invoiceRepository.findAllDetailedByIdIn(invoiceIds).stream()
                .collect(java.util.stream.Collectors.toMap(Invoice::getId, invoice -> invoice));
        return new PageResponse<>(
            invoiceIds.stream()
                .map(detailedInvoices::get)
                .map(invoice -> toResponse(invoice, actor))
                .toList(),
            invoices.getTotalElements(),
            pageNumber,
            pageSize
        );
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(Long userId, Long invoiceId) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Invoice invoice = requireDetailedInvoice(invoiceId);
        if (!canViewInvoice(actor, invoice)) {
            accessService.requireRead(actor, invoice.getContract().getDepartment().getId());
        }
        return toResponse(invoice, actor);
    }

    @Transactional
    public InvoiceResponse create(Long userId, CreateInvoiceRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Contract contract = requireActiveIncomeContract(request.contractId());
        accessService.requireWrite(actor, contract.getDepartment().getId());

        String invoiceCode = requiredText(request.invoiceCode(), "INVOICE_CODE_REQUIRED");
        String invoiceNo = requiredText(request.invoiceNo(), "INVOICE_NO_REQUIRED");
        validateUniqueInvoiceNumber(invoiceCode, invoiceNo, null);
        LocalDate periodMonth = resolvePeriod(request.invoiceDate(), request.periodMonth());
        Money amounts = normalMoney(
            request.amountGross(),
            request.amountTax(),
            request.amountNet()
        );
        List<InvoiceProjectAllocation> allocations = buildAllocations(
            request.allocations(),
            contract,
            amounts.net(),
            1
        );

        Invoice invoice = new Invoice();
        invoice.setCode(nextInvoiceCode());
        invoice.setInvoiceCode(invoiceCode);
        invoice.setInvoiceNo(invoiceNo);
        invoice.setKind(InvoiceKind.NORMAL);
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.setContract(contract);
        invoice.setInvoiceDate(request.invoiceDate());
        invoice.setPeriodMonth(periodMonth);
        invoice.setAmountGross(amounts.gross());
        invoice.setAmountTax(amounts.tax());
        invoice.setAmountNet(amounts.net());
        invoice.setCreatedBy(userId);
        invoice.replaceAllocations(allocations);
        invoice = invoiceRepository.saveAndFlush(invoice);

        InvoiceResponse response = toResponse(invoice, actor);
        auditService.record(userId, "INVOICE_CREATED", "INVOICE", invoice.getId(), null, response, null);
        return response;
    }

    @Transactional
    public InvoiceResponse updateDraft(Long userId, Long invoiceId, UpdateInvoiceRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Invoice invoice = requireDetailedInvoice(invoiceId);
        accessService.requireWrite(actor, invoice.getContract().getDepartment().getId());
        requireVersion(invoice, request.version());
        requireStatus(invoice, InvoiceStatus.DRAFT, "只有发票草稿可以编辑");

        Contract contract = requireActiveIncomeContract(request.contractId());
        accessService.requireWrite(actor, contract.getDepartment().getId());
        String invoiceCode = requiredText(request.invoiceCode(), "INVOICE_CODE_REQUIRED");
        String invoiceNo = requiredText(request.invoiceNo(), "INVOICE_NO_REQUIRED");
        validateUniqueInvoiceNumber(invoiceCode, invoiceNo, invoiceId);
        LocalDate periodMonth = resolvePeriod(request.invoiceDate(), request.periodMonth());
        Money amounts = normalMoney(
            request.amountGross(),
            request.amountTax(),
            request.amountNet()
        );
        List<InvoiceProjectAllocation> allocations = buildAllocations(
            request.allocations(),
            contract,
            amounts.net(),
            1
        );

        InvoiceResponse before = toResponse(invoice, actor);
        invoice.setInvoiceCode(invoiceCode);
        invoice.setInvoiceNo(invoiceNo);
        invoice.setContract(contract);
        invoice.setInvoiceDate(request.invoiceDate());
        invoice.setPeriodMonth(periodMonth);
        invoice.setAmountGross(amounts.gross());
        invoice.setAmountTax(amounts.tax());
        invoice.setAmountNet(amounts.net());
        invoice.replaceAllocations(allocations);
        invoice = invoiceRepository.saveAndFlush(invoice);
        InvoiceResponse after = toResponse(invoice, actor);
        auditService.record(userId, "INVOICE_UPDATED", "INVOICE", invoiceId, before, after, null);
        return after;
    }

    @Transactional
    public InvoiceResponse confirm(Long userId, Long invoiceId, InvoiceVersionRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Invoice invoice = requireDetailedInvoice(invoiceId);
        accessService.requireWrite(actor, invoice.getContract().getDepartment().getId());
        requireVersion(invoice, request.version());
        requireStatus(invoice, InvoiceStatus.DRAFT, "只有发票草稿可以确认");

        Contract contract = requireActiveIncomeContract(invoice.getContract().getId());
        validateExistingAllocations(invoice, contract);
        InvoiceResponse before = toResponse(invoice, actor);
        invoice.setStatus(InvoiceStatus.CONFIRMED);
        invoice.setConfirmedBy(actor);
        invoice.setConfirmedAt(Instant.now());
        invoice = invoiceRepository.saveAndFlush(invoice);
        InvoiceResponse after = toResponse(invoice, actor);
        auditService.record(userId, "INVOICE_CONFIRMED", "INVOICE", invoiceId, before, after, null);
        return after;
    }

    @Transactional
    public InvoiceResponse voidInvoice(Long userId, Long invoiceId, VoidInvoiceRequest request) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Invoice invoice = requireDetailedInvoice(invoiceId);
        accessService.requireWrite(actor, invoice.getContract().getDepartment().getId());
        requireVersion(invoice, request.version());
        requireStatus(invoice, InvoiceStatus.CONFIRMED, "只有已确认发票可以作废");

        if (invoiceRepository.existsByOriginalInvoiceIdAndKindAndStatus(
            invoice.getId(),
            InvoiceKind.RED,
            InvoiceStatus.CONFIRMED
        )) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "CONFIRMED_RED_INVOICE_EXISTS",
                "已存在已确认的红字发票，不能作废原发票"
            );
        }

        String reason = requiredText(request.reason(), "VOID_REASON_REQUIRED");
        InvoiceResponse before = toResponse(invoice, actor);
        invoice.setStatus(InvoiceStatus.VOID);
        invoice.setVoidedBy(actor);
        invoice.setVoidedAt(Instant.now());
        invoice.setVoidReason(reason);
        invoice = invoiceRepository.saveAndFlush(invoice);
        InvoiceResponse after = toResponse(invoice, actor);
        auditService.record(userId, "INVOICE_VOIDED", "INVOICE", invoiceId, before, after, reason);
        return after;
    }

    @Transactional
    public InvoiceResponse createRed(
        Long userId,
        Long originalInvoiceId,
        CreateRedInvoiceRequest request
    ) {
        UserAccount actor = accessService.requireBusinessUser(userId);
        Invoice original = invoiceRepository.findForUpdateById(originalInvoiceId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "INVOICE_NOT_FOUND",
                "原发票不存在"
            ));
        accessService.requireWrite(actor, original.getContract().getDepartment().getId());
        requireKind(original, InvoiceKind.NORMAL);
        requireStatus(original, InvoiceStatus.CONFIRMED, "原发票必须已确认");

        Contract contract = requireRedCorrectionIncomeContract(original.getContract());
        List<InvoiceProjectAllocation> originalAllocations =
            allocationRepository.findByInvoiceIdOrderByIdAsc(originalInvoiceId);
        if (originalAllocations.isEmpty()) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "ORIGINAL_ALLOCATIONS_MISSING",
                "原发票缺少项目分配，不能红冲"
            );
        }

        CreateRedInvoiceRequest safeRequest = request == null
            ? new CreateRedInvoiceRequest(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
            )
            : request;
        String invoiceCode = optionalText(safeRequest.invoiceCode());
        String invoiceNo = optionalText(safeRequest.invoiceNo());
        if ((invoiceCode == null) != (invoiceNo == null)) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVOICE_IDENTITY_INCOMPLETE",
                "红字发票代码和号码必须同时填写或同时留空"
            );
        }
        if (invoiceCode != null) {
            validateUniqueInvoiceNumber(invoiceCode, invoiceNo, null);
        }
        LocalDate invoiceDate = safeRequest.invoiceDate() == null
            ? original.getInvoiceDate()
            : safeRequest.invoiceDate();
        LocalDate periodMonth = resolvePeriod(
            invoiceDate,
            safeRequest.periodMonth() == null ? null : safeRequest.periodMonth()
        );
        boolean customAmounts = safeRequest.amountGross() != null
            || safeRequest.amountTax() != null
            || safeRequest.amountNet() != null;
        boolean customAllocations = safeRequest.allocations() != null;
        boolean custom = customAmounts || customAllocations;
        String redReason = optionalText(safeRequest.reason());
        Money redAmounts;
        List<InvoiceProjectAllocation> redAllocations;
        if (custom) {
            if (!customAmounts || safeRequest.allocations() == null
                || safeRequest.allocations().isEmpty()) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "RED_INVOICE_FIELDS_INCOMPLETE",
                    "部分红冲必须同时填写含税金额、税额、不含税金额和项目分配"
                );
            }
            redReason = requiredText(
                safeRequest.reason(),
                "RED_INVOICE_REASON_REQUIRED"
            );
            redAmounts = customRedMoney(
                safeRequest.amountGross(),
                safeRequest.amountTax(),
                safeRequest.amountNet()
            );
            redAllocations = buildRedAllocationsFromOriginal(
                safeRequest.allocations(),
                originalAllocations,
                redAmounts.net()
            );
        } else {
            redAmounts = redMoney(
                original.getAmountGross(),
                original.getAmountTax(),
                original.getAmountNet()
            );
            redAllocations = reverseAllocations(originalAllocations);
        }

        Invoice red = new Invoice();
        red.setCode(nextInvoiceCode());
        red.setInvoiceCode(invoiceCode);
        red.setInvoiceNo(invoiceNo);
        red.setKind(InvoiceKind.RED);
        red.setStatus(InvoiceStatus.CONFIRMED);
        red.setContract(contract);
        red.setOriginalInvoice(original);
        red.setInvoiceDate(invoiceDate);
        red.setPeriodMonth(periodMonth);
        red.setAmountGross(redAmounts.gross());
        red.setAmountTax(redAmounts.tax());
        red.setAmountNet(redAmounts.net());
        red.setConfirmedBy(actor);
        red.setConfirmedAt(Instant.now());
        red.setCreatedBy(userId);
        red.replaceAllocations(redAllocations);
        validateRedCap(original, originalAllocations, red);
        red = invoiceRepository.saveAndFlush(red);

        InvoiceResponse response = toResponse(red, actor);
        auditService.record(
            userId,
            "INVOICE_RED_CREATED",
            "INVOICE",
            red.getId(),
            originalInvoiceRef(original),
            response,
            "红冲原发票 " + original.getCode()
        );
        return response;
    }

    private Contract requireActiveIncomeContract(Long contractId) {
        Contract contract = requireContract(contractId);
        if (contract.getContractType() != ContractType.INCOME) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INCOME_CONTRACT_REQUIRED",
                "发票必须关联收入合同"
            );
        }
        if (contract.getStatus() != ContractStatus.ACTIVE) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "ACTIVE_CONTRACT_REQUIRED",
                "只有生效中的收入合同可以开具发票"
            );
        }
        return contract;
    }

    private Contract requireRedCorrectionIncomeContract(Contract contract) {
        if (contract.getContractType() != ContractType.INCOME) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INCOME_CONTRACT_REQUIRED",
                "发票必须关联收入合同"
            );
        }
        if (contract.getStatus() == ContractStatus.DRAFT
            || contract.getStatus() == ContractStatus.VOID) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "RED_CONTRACT_STATUS_INVALID",
                "草稿或作废合同不能创建红字发票"
            );
        }
        return contract;
    }

    private void requireProjectPostingState(BusinessProject project) {
        if (project.getStatus() == ProjectStatus.DRAFT
            || project.getStatus() == ProjectStatus.TERMINATED
            || project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "PROJECT_NOT_POSTABLE",
                "草稿、已终止或已归档项目不能确认发票收入"
            );
        }
    }

    private Contract requireContract(Long contractId) {
        return contractRepository.findById(contractId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.BAD_REQUEST,
                "CONTRACT_NOT_FOUND",
                "收入合同不存在"
            ));
    }

    private Invoice requireDetailedInvoice(Long invoiceId) {
        return invoiceRepository.findDetailedById(invoiceId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "INVOICE_NOT_FOUND",
                "发票不存在"
            ));
    }

    private List<InvoiceProjectAllocation> buildAllocations(
        List<InvoiceAllocationRequest> requests,
        Contract contract,
        BigDecimal expectedNet,
        int direction
    ) {
        if (requests == null || requests.isEmpty()) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "ALLOCATION_REQUIRED",
                "发票至少需要一个项目分配"
            );
        }
        Map<Long, ContractProjectRelation> linkedProjects = new LinkedHashMap<>();
        for (ContractProjectRelation relation :
            contractProjectRepository.findByContractIdOrderByAllocationRatioDesc(contract.getId())) {
            linkedProjects.put(relation.getProject().getId(), relation);
        }
        Set<Long> seen = new HashSet<>();
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        List<InvoiceProjectAllocation> allocations = new ArrayList<>();
        for (InvoiceAllocationRequest request : requests) {
            if (!seen.add(request.projectId())) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "DUPLICATE_PROJECT_ALLOCATION",
                    "同一项目不能重复分配"
                );
            }
            ContractProjectRelation relation = linkedProjects.get(request.projectId());
            if (relation == null) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "PROJECT_NOT_LINKED_TO_CONTRACT",
                    "分配项目未关联到所选收入合同"
                );
            }
            BigDecimal amount = money(request.allocatedNetAmount());
            if (direction > 0 && amount.signum() <= 0) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "NORMAL_ALLOCATION_NOT_POSITIVE",
                    "正常发票的项目分配金额必须大于零"
                );
            }
            if (direction < 0 && amount.signum() >= 0) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "RED_ALLOCATION_NOT_NEGATIVE",
                    "红字发票的项目分配金额必须为负数"
                );
            }
            BusinessProject project = relation.getProject();
            requireProjectPostingState(project);
            InvoiceProjectAllocation allocation = new InvoiceProjectAllocation();
            allocation.setProject(project);
            allocation.setAccountingDepartment(project.getDepartment());
            allocation.setAllocatedNetAmount(amount);
            allocations.add(allocation);
            sum = sum.add(amount);
        }
        if (sum.compareTo(expectedNet) != 0) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "ALLOCATION_SUM_MISMATCH",
                "项目分配金额合计必须等于发票不含税金额"
            );
        }
        return allocations;
    }

    private List<InvoiceProjectAllocation> reverseAllocations(
        List<InvoiceProjectAllocation> originals
    ) {
        Set<Long> linkedProjectIds = originals
            .stream()
            .map(allocation -> allocation.getProject().getId())
            .collect(java.util.stream.Collectors.toSet());
        List<InvoiceProjectAllocation> reversed = new ArrayList<>();
        for (InvoiceProjectAllocation original : originals) {
            if (!linkedProjectIds.contains(original.getProject().getId())) {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "PROJECT_NO_LONGER_LINKED_TO_CONTRACT",
                    "原发票项目已不在收入合同中，不能红冲"
                );
            }
            InvoiceProjectAllocation allocation = new InvoiceProjectAllocation();
            allocation.setProject(original.getProject());
            allocation.setAccountingDepartment(original.getAccountingDepartment());
            allocation.setAllocatedNetAmount(original.getAllocatedNetAmount().negate());
            reversed.add(allocation);
        }
        return reversed;
    }

    private List<InvoiceProjectAllocation> buildRedAllocationsFromOriginal(
        List<InvoiceAllocationRequest> requests,
        List<InvoiceProjectAllocation> originals,
        BigDecimal expectedNet
    ) {
        Map<Long, InvoiceProjectAllocation> originalByProject = new HashMap<>();
        for (InvoiceProjectAllocation original : originals) {
            originalByProject.put(original.getProject().getId(), original);
        }

        Set<Long> seen = new HashSet<>();
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        List<InvoiceProjectAllocation> allocations = new ArrayList<>();
        for (InvoiceAllocationRequest request : requests) {
            if (!seen.add(request.projectId())) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "DUPLICATE_PROJECT_ALLOCATION",
                    "同一项目不能重复分配"
                );
            }
            InvoiceProjectAllocation original = originalByProject.get(request.projectId());
            if (original == null) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "RED_ALLOCATION_NOT_IN_ORIGINAL",
                    "红字发票项目分配必须是原发票分配的子集"
                );
            }
            BigDecimal amount = money(request.allocatedNetAmount());
            if (amount.signum() >= 0) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "RED_ALLOCATION_NOT_NEGATIVE",
                    "红字发票的项目分配金额必须为负数"
                );
            }

            InvoiceProjectAllocation allocation = new InvoiceProjectAllocation();
            allocation.setProject(original.getProject());
            allocation.setAccountingDepartment(original.getAccountingDepartment());
            allocation.setAllocatedNetAmount(amount);
            allocations.add(allocation);
            sum = sum.add(amount);
        }
        if (sum.compareTo(expectedNet) != 0) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "ALLOCATION_SUM_MISMATCH",
                "项目分配合计必须等于发票不含税金额"
            );
        }
        return allocations;
    }

    private void validateExistingAllocations(Invoice invoice, Contract contract) {
        Set<Long> linkedProjectIds = contractProjectRepository
            .findByContractIdOrderByAllocationRatioDesc(contract.getId())
            .stream()
            .map(relation -> relation.getProject().getId())
            .collect(java.util.stream.Collectors.toSet());
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (InvoiceProjectAllocation allocation : invoice.getAllocations()) {
            requireProjectPostingState(allocation.getProject());
            if (!linkedProjectIds.contains(allocation.getProject().getId())) {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "PROJECT_NOT_LINKED_TO_CONTRACT",
                    "发票项目已不在所选收入合同中，不能确认"
                );
            }
            allocation.setAccountingDepartment(allocation.getProject().getDepartment());
            sum = sum.add(allocation.getAllocatedNetAmount());
        }
        if (sum.compareTo(invoice.getAmountNet()) != 0) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "ALLOCATION_SUM_MISMATCH",
                "项目分配金额合计必须等于发票不含税金额"
            );
        }
    }

    private void validateRedCap(
        Invoice original,
        List<InvoiceProjectAllocation> originalAllocations,
        Invoice candidate
    ) {
        List<Invoice> existingReds = invoiceRepository
            .findByOriginalInvoiceIdAndKindAndStatusOrderByCreatedAtAsc(
                original.getId(),
                InvoiceKind.RED,
                InvoiceStatus.CONFIRMED
            );
        BigDecimal existingGross = BigDecimal.ZERO.setScale(2);
        BigDecimal existingTax = BigDecimal.ZERO.setScale(2);
        BigDecimal existingNet = BigDecimal.ZERO.setScale(2);
        Map<Long, BigDecimal> allocatedByProject = new HashMap<>();
        for (Invoice red : existingReds) {
            existingGross = existingGross.add(red.getAmountGross().abs());
            existingTax = existingTax.add(red.getAmountTax().abs());
            existingNet = existingNet.add(red.getAmountNet().abs());
            for (InvoiceProjectAllocation allocation : red.getAllocations()) {
                allocatedByProject.merge(
                    allocation.getProject().getId(),
                    allocation.getAllocatedNetAmount().abs(),
                    BigDecimal::add
                );
            }
        }
        if (existingGross.add(candidate.getAmountGross().abs()).compareTo(original.getAmountGross()) > 0
            || existingTax.add(candidate.getAmountTax().abs()).compareTo(original.getAmountTax()) > 0
            || existingNet.add(candidate.getAmountNet().abs()).compareTo(original.getAmountNet()) > 0) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "RED_INVOICE_AMOUNT_EXCEEDED",
                "累计红冲金额不能超过原发票金额"
            );
        }
        for (InvoiceProjectAllocation allocation : candidate.getAllocations()) {
            BigDecimal originalAllocation = originalAllocations.stream()
                .filter(item -> item.getProject().getId().equals(allocation.getProject().getId()))
                .map(InvoiceProjectAllocation::getAllocatedNetAmount)
                .findFirst()
                .orElseThrow(() -> new ApiException(
                    HttpStatus.CONFLICT,
                    "RED_ALLOCATION_PROJECT_MISMATCH",
                    "红字发票项目分配与原发票不一致"
                ));
            BigDecimal cumulative = allocatedByProject.getOrDefault(
                allocation.getProject().getId(),
                BigDecimal.ZERO
            ).add(allocation.getAllocatedNetAmount().abs());
            if (cumulative.compareTo(originalAllocation) > 0) {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "RED_PROJECT_ALLOCATION_EXCEEDED",
                    "项目累计红冲金额不能超过原项目分配金额"
                );
            }
        }
    }

    private Money normalMoney(BigDecimal gross, BigDecimal tax, BigDecimal net) {
        BigDecimal safeGross = money(gross);
        BigDecimal safeTax = money(tax);
        BigDecimal safeNet = money(net);
        if (safeGross.signum() <= 0 || safeTax.signum() < 0 || safeNet.signum() <= 0) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_NORMAL_INVOICE_AMOUNT",
                "正常发票含税金额和不含税金额必须大于零，税额不能为负"
            );
        }
        requireAmountEquation(safeGross, safeTax, safeNet);
        return new Money(safeGross, safeTax, safeNet);
    }

    private Money redMoney(BigDecimal gross, BigDecimal tax, BigDecimal net) {
        BigDecimal safeGross = money(gross).negate();
        BigDecimal safeTax = money(tax).negate();
        BigDecimal safeNet = money(net).negate();
        if (safeGross.signum() >= 0 || safeTax.signum() > 0 || safeNet.signum() >= 0) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "INVALID_RED_INVOICE_AMOUNT",
                "红字发票金额必须为负数"
            );
        }
        requireAmountEquation(safeGross, safeTax, safeNet);
        return new Money(safeGross, safeTax, safeNet);
    }

    private Money customRedMoney(BigDecimal gross, BigDecimal tax, BigDecimal net) {
        BigDecimal safeGross = money(gross);
        BigDecimal safeTax = money(tax);
        BigDecimal safeNet = money(net);
        if (safeGross.signum() >= 0 || safeTax.signum() > 0 || safeNet.signum() >= 0) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_RED_INVOICE_AMOUNT",
                "红字发票含税金额和不含税金额必须为负数，税额不能为正数"
            );
        }
        requireAmountEquation(safeGross, safeTax, safeNet);
        return new Money(safeGross, safeTax, safeNet);
    }

    private void requireAmountEquation(BigDecimal gross, BigDecimal tax, BigDecimal net) {
        if (gross.compareTo(net.add(tax)) != 0) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVOICE_AMOUNT_MISMATCH",
                "发票含税金额必须等于不含税金额加税额"
            );
        }
    }

    private BigDecimal money(BigDecimal value) {
        if (value == null) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "AMOUNT_REQUIRED",
                "金额不能为空"
            );
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "AMOUNT_SCALE_INVALID",
                "金额最多只能保留两位小数"
            );
        }
    }

    private LocalDate resolvePeriod(LocalDate invoiceDate, LocalDate requestedPeriod) {
        if (invoiceDate == null) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVOICE_DATE_REQUIRED",
                "开票日期不能为空"
            );
        }
        LocalDate period = requestedPeriod == null
            ? invoiceDate.withDayOfMonth(1)
            : requestedPeriod;
        if (period.getDayOfMonth() != 1) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_PERIOD_MONTH",
                "会计期间必须是月份的第一天"
            );
        }
        return period;
    }

    private void validateUniqueInvoiceNumber(
        String invoiceCode,
        String invoiceNo,
        Long currentInvoiceId
    ) {
        invoiceRepository
            .findByInvoiceCodeIgnoreCaseAndInvoiceNoIgnoreCase(invoiceCode, invoiceNo)
            .filter(existing -> !existing.getId().equals(currentInvoiceId))
            .ifPresent(existing -> {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVOICE_NUMBER_EXISTS",
                    "发票代码和号码已存在"
                );
            });
    }

    private void requireVersion(Invoice invoice, int version) {
        if (invoice.getVersion() != version) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "STALE_DATA",
                "发票已被其他用户修改，请刷新后重试"
            );
        }
    }

    private void requireStatus(Invoice invoice, InvoiceStatus expected, String message) {
        if (invoice.getStatus() != expected) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "INVALID_INVOICE_STATUS",
                message
            );
        }
    }

    private void requireKind(Invoice invoice, InvoiceKind expected) {
        if (invoice.getKind() != expected) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "INVALID_INVOICE_KIND",
                "该操作仅适用于正常发票"
            );
        }
    }

    private boolean canViewInvoice(UserAccount actor, Invoice invoice) {
        return accessService.canRead(actor, invoice.getContract().getDepartment().getId())
            || invoice.getAllocations().stream().anyMatch(allocation ->
                accessService.canRead(actor, allocation.getAccountingDepartment().getId())
            );
    }

    private InvoiceResponse toResponse(Invoice invoice, UserAccount actor) {
        boolean amountsVisible = accessService.canRead(
            actor,
            invoice.getContract().getDepartment().getId()
        );
        List<InvoiceProjectAllocation> allocations = invoice.getAllocations().stream()
            .filter(allocation -> accessService.canRead(
                actor,
                allocation.getAccountingDepartment().getId()
            ))
            .toList();
        return new InvoiceResponse(
            invoice.getId(),
            invoice.getCode(),
            invoice.getInvoiceCode(),
            invoice.getInvoiceNo(),
            invoice.getKind(),
            invoice.getStatus(),
            new InvoiceResponse.ContractRef(
                invoice.getContract().getId(),
                invoice.getContract().getCode(),
                invoice.getContract().getName(),
                invoice.getContract().getContractType(),
                invoice.getContract().getStatus(),
                new InvoiceResponse.DepartmentRef(
                    invoice.getContract().getDepartment().getId(),
                    invoice.getContract().getDepartment().getCode(),
                    invoice.getContract().getDepartment().getName()
                ),
                new InvoiceResponse.CounterpartyRef(
                    invoice.getContract().getCounterparty().getId(),
                    invoice.getContract().getCounterparty().getCode(),
                    invoice.getContract().getCounterparty().getName()
                )
            ),
            originalInvoiceRef(invoice.getOriginalInvoice()),
            invoice.getInvoiceDate(),
            invoice.getPeriodMonth(),
            amountsVisible,
            amountsVisible
                ? new InvoiceResponse.MoneyView(
                    invoice.getAmountGross(),
                    invoice.getAmountTax(),
                    invoice.getAmountNet()
                )
                : null,
            allocations.stream()
                .map(this::toAllocationResponse)
                .toList(),
            userRef(invoice.getConfirmedBy()),
            invoice.getConfirmedAt(),
            userRef(invoice.getVoidedBy()),
            invoice.getVoidedAt(),
            invoice.getVoidReason(),
            invoice.getVersion(),
            invoice.getCreatedAt(),
            invoice.getUpdatedAt()
        );
    }

    private InvoiceResponse.AllocationView toAllocationResponse(
        InvoiceProjectAllocation allocation
    ) {
        Department department = allocation.getAccountingDepartment();
        return new InvoiceResponse.AllocationView(
            allocation.getId(),
            allocation.getProject().getId(),
            allocation.getProject().getCode(),
            allocation.getProject().getName(),
            new InvoiceResponse.DepartmentRef(
                department.getId(),
                department.getCode(),
                department.getName()
            ),
            allocation.getAllocatedNetAmount()
        );
    }

    private InvoiceResponse.OriginalInvoiceRef originalInvoiceRef(Invoice invoice) {
        return invoice == null
            ? null
            : new InvoiceResponse.OriginalInvoiceRef(
                invoice.getId(),
                invoice.getCode(),
                invoice.getInvoiceCode(),
                invoice.getInvoiceNo(),
                invoice.getKind(),
                invoice.getStatus()
            );
    }

    private InvoiceResponse.UserRef userRef(UserAccount user) {
        return user == null
            ? null
            : new InvoiceResponse.UserRef(user.getId(), user.getDisplayName());
    }

    private String nextInvoiceCode() {
        Long sequence = jdbcTemplate.queryForObject("select nextval('invoice_code_seq')", Long.class);
        return "INV-%d-%06d".formatted(
            LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear(),
            sequence
        );
    }

    private String requiredText(String value, String code) {
        if (value == null || value.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, code, "必填字段不能为空");
        }
        return value.trim();
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record Money(BigDecimal gross, BigDecimal tax, BigDecimal net) {
    }
}
