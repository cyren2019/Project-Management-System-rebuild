package com.company.biz.counterparty;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import com.company.biz.common.PageResponse;
import com.company.biz.security.BusinessAccessService;
import com.company.biz.user.UserAccount;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CounterpartyService {

    private final CounterpartyRepository repository;
    private final BusinessAccessService accessService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public CounterpartyService(
        CounterpartyRepository repository,
        BusinessAccessService accessService,
        AuditService auditService,
        JdbcTemplate jdbcTemplate
    ) {
        this.repository = repository;
        this.accessService = accessService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<CounterpartyResponse> list(
        Long userId,
        String keyword,
        CounterpartyType type,
        CounterpartyStatus status,
        int page,
        int size
    ) {
        accessService.requireBusinessUser(userId);
        int pageNumber = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 200);
        Specification<Counterparty> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (keyword != null && !keyword.isBlank()) {
                String value = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(builder.or(
                    builder.like(builder.lower(root.get("name")), value),
                    builder.like(builder.lower(root.get("code")), value),
                    builder.like(builder.lower(root.get("taxNumber")), value)
                ));
            }
            if (type != null) {
                predicates.add(builder.equal(root.get("partyType"), type));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<CounterpartyResponse> result = repository.findAll(
            specification,
            PageRequest.of(pageNumber - 1, pageSize, Sort.by("name").ascending())
        ).map(CounterpartyResponse::from);
        return PageResponse.from(result);
    }

    @Transactional
    public CounterpartyResponse create(Long userId, CreateCounterpartyRequest request) {
        UserAccount user = accessService.requireBusinessUser(userId);
        if (!accessService.canWriteAnywhere(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "当前角色不能新增往来单位");
        }
        String name = request.name().trim();
        repository.findByNameIgnoreCase(name).ifPresent(existing -> {
            throw new ApiException(HttpStatus.CONFLICT, "COUNTERPARTY_NAME_EXISTS", "往来单位名称已存在");
        });
        Counterparty item = new Counterparty();
        item.setCode(nextCode());
        item.setName(name);
        item.setPartyType(request.partyType());
        item.setTaxNumber(trimToNull(request.taxNumber()));
        item.setContactName(trimToNull(request.contactName()));
        item.setPhone(trimToNull(request.phone()));
        item = repository.save(item);
        auditService.record(userId, "COUNTERPARTY_CREATED", "COUNTERPARTY", item.getId(), null, CounterpartyResponse.from(item), null);
        return CounterpartyResponse.from(item);
    }

    @Transactional
    public CounterpartyResponse update(
        Long userId,
        Long counterpartyId,
        UpdateCounterpartyRequest request
    ) {
        UserAccount user = accessService.requireBusinessUser(userId);
        if (!accessService.canWriteAnywhere(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "当前角色不能修改往来单位");
        }
        Counterparty item = repository.findById(counterpartyId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COUNTERPARTY_NOT_FOUND", "往来单位不存在"));
        if (item.getVersion() != request.version()) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA", "往来单位已被其他用户修改，请刷新后重试");
        }
        String name = request.name().trim();
        repository.findByNameIgnoreCase(name)
            .filter(existing -> !existing.getId().equals(counterpartyId))
            .ifPresent(existing -> {
                throw new ApiException(HttpStatus.CONFLICT, "COUNTERPARTY_NAME_EXISTS", "往来单位名称已存在");
            });
        CounterpartyResponse before = CounterpartyResponse.from(item);
        item.setName(name);
        item.setPartyType(request.partyType());
        item.setTaxNumber(trimToNull(request.taxNumber()));
        item.setContactName(trimToNull(request.contactName()));
        item.setPhone(trimToNull(request.phone()));
        item.setStatus(request.status());
        item = repository.saveAndFlush(item);
        CounterpartyResponse after = CounterpartyResponse.from(item);
        auditService.record(userId, "COUNTERPARTY_UPDATED", "COUNTERPARTY", counterpartyId, before, after, null);
        return after;
    }

    private String nextCode() {
        Long sequence = jdbcTemplate.queryForObject(
            "select nextval('counterparty_code_seq')",
            Long.class
        );
        int year = LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear();
        return "PARTY-%d-%06d".formatted(year, sequence);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
