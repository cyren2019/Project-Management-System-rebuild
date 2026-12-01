package com.company.biz.audit;

import com.company.biz.common.RequestIds;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditRecordRepository repository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditRecordRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(
        Long operatorId,
        String action,
        String entityType,
        Object entityId,
        Object before,
        Object after,
        String reason
    ) {
        AuditRecord record = new AuditRecord();
        record.setOperatorId(operatorId);
        record.setAction(action);
        record.setEntityType(entityType);
        record.setEntityId(entityId == null ? null : entityId.toString());
        record.setBeforeData(json(before));
        record.setAfterData(json(after));
        record.setReason(reason);
        record.setRequestId(RequestIds.current());
        repository.save(record);
    }

    private String json(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String text) {
            return text;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return "{\"serializationError\":true}";
        }
    }
}
