package com.company.biz.invoice;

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
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    @GetMapping
    PageResponse<InvoiceResponse> list(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Long contractId,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) InvoiceStatus status,
        @RequestParam(required = false) InvoiceKind kind,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(
            principal.id(),
            keyword,
            contractId,
            departmentId,
            status,
            kind,
            page,
            size
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    InvoiceResponse create(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @Valid @RequestBody CreateInvoiceRequest request
    ) {
        return service.create(principal.id(), request);
    }

    @GetMapping("/{id}")
    InvoiceResponse get(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id
    ) {
        return service.get(principal.id(), id);
    }

    @PutMapping("/{id}")
    InvoiceResponse updateDraft(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody UpdateInvoiceRequest request
    ) {
        return service.updateDraft(principal.id(), id, request);
    }

    @PostMapping("/{id}/confirm")
    InvoiceResponse confirm(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody InvoiceVersionRequest request
    ) {
        return service.confirm(principal.id(), id, request);
    }

    @PostMapping("/{id}/void")
    InvoiceResponse voidInvoice(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody VoidInvoiceRequest request
    ) {
        return service.voidInvoice(principal.id(), id, request);
    }

    @PostMapping("/{id}/red")
    @ResponseStatus(HttpStatus.CREATED)
    InvoiceResponse createRed(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody(required = false) CreateRedInvoiceRequest request
    ) {
        return service.createRed(principal.id(), id, request);
    }
}
