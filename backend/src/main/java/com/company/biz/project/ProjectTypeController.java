package com.company.biz.project;

import com.company.biz.security.BusinessAccessService;
import com.company.biz.security.AppUserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/project-types")
public class ProjectTypeController {

    private final ProjectTypeService service;
    private final BusinessAccessService accessService;

    public ProjectTypeController(ProjectTypeService service, BusinessAccessService accessService) {
        this.service = service;
        this.accessService = accessService;
    }

    @GetMapping
    List<ProjectTypeResponse> list(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        if (!principal.systemAdmin()) {
            accessService.requireBusinessUser(principal.id());
        }
        return service.list(activeOnly);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SYSTEM_ADMIN') or hasAuthority('BUSINESS_ADMIN')")
    ProjectTypeResponse create(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @Valid @RequestBody CreateProjectTypeRequest request
    ) {
        return service.create(principal.id(), request);
    }

    @PutMapping("/{code}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN') or hasAuthority('BUSINESS_ADMIN')")
    ProjectTypeResponse update(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable String code,
        @Valid @RequestBody UpdateProjectTypeRequest request
    ) {
        return service.update(principal.id(), code, request);
    }
}
