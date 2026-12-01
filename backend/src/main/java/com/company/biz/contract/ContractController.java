package com.company.biz.contract;

import com.company.biz.common.PageResponse;
import com.company.biz.security.AppUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService service;

    public ContractController(ContractService service) {
        this.service = service;
    }

    @GetMapping
    PageResponse<ContractResponse> list(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) ContractType type,
        @RequestParam(required = false) ContractStatus status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(principal.id(), keyword, departmentId, type, status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ContractDetailResponse create(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @Valid @RequestBody CreateContractRequest request
    ) {
        return service.create(principal.id(), request);
    }

    @GetMapping("/{id}")
    ContractDetailResponse get(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id
    ) {
        return service.get(principal.id(), id);
    }

    @PutMapping("/{id}")
    ContractResponse updateDraft(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody UpdateContractRequest request
    ) {
        return service.updateDraft(principal.id(), id, request);
    }

    @PutMapping("/{id}/projects")
    ContractResponse updateProjects(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody ProjectAllocationsRequest request
    ) {
        return service.updateProjectAllocations(principal.id(), id, request);
    }

    @PostMapping("/{id}/activate")
    ContractResponse activate(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody ContractVersionRequest request
    ) {
        return service.activate(principal.id(), id, request);
    }

    @PostMapping("/{id}/status")
    ContractResponse changeStatus(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody ChangeContractStatusRequest request
    ) {
        return service.changeStatus(principal.id(), id, request);
    }

    @PostMapping("/{id}/changes")
    @ResponseStatus(HttpStatus.CREATED)
    ContractChangeResponse createChange(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody CreateContractChangeRequest request
    ) {
        return service.createChange(principal.id(), id, request);
    }

    @PostMapping("/{id}/changes/{changeId}/approve")
    ContractChangeResponse approveChange(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @PathVariable Long changeId,
        @Valid @RequestBody ContractVersionRequest request
    ) {
        return service.approveChange(principal.id(), id, changeId, request);
    }

    @PostMapping("/{id}/changes/{changeId}/reject")
    ContractChangeResponse rejectChange(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @PathVariable Long changeId,
        @Valid @RequestBody RejectContractChangeRequest request
    ) {
        return service.rejectChange(principal.id(), id, changeId, request);
    }
}
