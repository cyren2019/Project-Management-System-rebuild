package com.company.biz.project;

import com.company.biz.common.PageResponse;
import com.company.biz.security.AppUserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService service;

    public ProjectController(ProjectService service) {
        this.service = service;
    }

    @GetMapping
    PageResponse<ProjectResponse> list(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) ProjectStatus status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(principal.id(), keyword, departmentId, type, status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProjectResponse create(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @Valid @RequestBody CreateProjectRequest request
    ) {
        return service.create(principal.id(), request);
    }

    @GetMapping("/{id}")
    ProjectResponse get(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id
    ) {
        return service.get(principal.id(), id);
    }

    @PutMapping("/{id}")
    ProjectResponse update(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody UpdateProjectRequest request
    ) {
        return service.update(principal.id(), id, request);
    }

    @PostMapping("/{id}/status")
    ProjectResponse changeStatus(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody ChangeProjectStatusRequest request
    ) {
        return service.changeStatus(principal.id(), id, request);
    }

    @PostMapping("/{id}/department-change")
    ProjectResponse changeDepartment(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody ChangeProjectDepartmentRequest request
    ) {
        return service.changeDepartment(principal.id(), id, request);
    }

    @GetMapping("/{id}/department-history")
    List<ProjectDepartmentHistoryResponse> departmentHistory(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id
    ) {
        return service.departmentHistory(principal.id(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteDraft(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @PathVariable Long id
    ) {
        service.deleteDraft(principal.id(), id);
    }
}
