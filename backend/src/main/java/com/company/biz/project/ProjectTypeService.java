package com.company.biz.project;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectTypeService {

    private final ProjectTypeRepository repository;
    private final AuditService auditService;

    public ProjectTypeService(ProjectTypeRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ProjectTypeResponse> list(boolean activeOnly) {
        return repository.findAllByOrderBySortOrderAsc().stream()
            .filter(item -> !activeOnly || item.isActive())
            .map(ProjectTypeResponse::from)
            .toList();
    }

    @Transactional
    public ProjectTypeResponse create(Long operatorId, CreateProjectTypeRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (repository.existsById(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "PROJECT_TYPE_EXISTS", "项目类型编码已存在");
        }
        if (repository.findByNameIgnoreCase(request.name().trim()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "PROJECT_TYPE_NAME_EXISTS", "项目类型名称已存在");
        }
        ProjectTypeDefinition item = new ProjectTypeDefinition();
        item.setCode(code);
        item.setName(request.name().trim());
        item.setSortOrder(request.sortOrder());
        item = repository.save(item);
        ProjectTypeResponse response = ProjectTypeResponse.from(item);
        auditService.record(operatorId, "PROJECT_TYPE_CREATED", "PROJECT_TYPE", code, null, response, null);
        return response;
    }

    @Transactional
    public ProjectTypeResponse update(
        Long operatorId,
        String code,
        UpdateProjectTypeRequest request
    ) {
        ProjectTypeDefinition item = repository.findById(code)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PROJECT_TYPE_NOT_FOUND", "项目类型不存在"));
        if (item.getVersion() != request.version()) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "项目类型已被修改，请刷新后重试");
        }
        repository.findByNameIgnoreCase(request.name().trim())
            .filter(existing -> !existing.getCode().equals(code))
            .ifPresent(existing -> {
                throw new ApiException(HttpStatus.CONFLICT, "PROJECT_TYPE_NAME_EXISTS", "项目类型名称已存在");
            });
        ProjectTypeResponse before = ProjectTypeResponse.from(item);
        item.setName(request.name().trim());
        item.setActive(request.active());
        item.setSortOrder(request.sortOrder());
        item = repository.saveAndFlush(item);
        ProjectTypeResponse after = ProjectTypeResponse.from(item);
        auditService.record(operatorId, "PROJECT_TYPE_UPDATED", "PROJECT_TYPE", code, before, after, null);
        return after;
    }
}
