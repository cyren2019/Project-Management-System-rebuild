package com.company.biz.counterparty;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CounterpartyRepository
    extends JpaRepository<Counterparty, Long>, JpaSpecificationExecutor<Counterparty> {

    Optional<Counterparty> findByNameIgnoreCase(String name);

    long countByPartyTypeNot(CounterpartyType partyType);
}
