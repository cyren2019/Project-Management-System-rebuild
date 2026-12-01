package com.company.biz.counterparty;

import java.time.Instant;

public record CounterpartyResponse(
    Long id,
    String code,
    String name,
    CounterpartyType partyType,
    String taxNumber,
    String contactName,
    String phone,
    CounterpartyStatus status,
    int version,
    Instant createdAt
) {

    public static CounterpartyResponse from(Counterparty item) {
        return new CounterpartyResponse(
            item.getId(),
            item.getCode(),
            item.getName(),
            item.getPartyType(),
            item.getTaxNumber(),
            item.getContactName(),
            item.getPhone(),
            item.getStatus(),
            item.getVersion(),
            item.getCreatedAt()
        );
    }
}
