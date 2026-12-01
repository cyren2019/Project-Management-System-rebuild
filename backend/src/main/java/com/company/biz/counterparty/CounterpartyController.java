package com.company.biz.counterparty;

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
@RequestMapping("/api/counterparties")
public class CounterpartyController {

    private final CounterpartyService service;

    public CounterpartyController(CounterpartyService service) {
        this.service = service;
    }

    @GetMapping
    PageResponse<CounterpartyResponse> list(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) CounterpartyType type,
        @RequestParam(required = false) CounterpartyStatus status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(principal.id(), keyword, type, status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CounterpartyResponse create(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @Valid @RequestBody CreateCounterpartyRequest request
    ) {
        return service.create(principal.id(), request);
    }

    @PutMapping("/{id}")
    CounterpartyResponse update(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody UpdateCounterpartyRequest request
    ) {
        return service.update(principal.id(), id, request);
    }
}
