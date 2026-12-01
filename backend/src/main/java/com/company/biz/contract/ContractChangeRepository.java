package com.company.biz.contract;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContractChangeRepository extends JpaRepository<ContractChange, Long> {

    @EntityGraph(attributePaths = {
        "approvedBy",
        "rejectedBy",
        "projectAllocations",
        "projectAllocations.project"
    })
    List<ContractChange> findByContractIdOrderByCreatedAtDesc(Long contractId);

    @EntityGraph(attributePaths = {
        "approvedBy",
        "rejectedBy",
        "projectAllocations",
        "projectAllocations.project"
    })
    Optional<ContractChange> findByIdAndContractId(Long id, Long contractId);
}
