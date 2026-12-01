package com.company.biz.contract;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

public interface ContractRepository
    extends JpaRepository<Contract, Long>, JpaSpecificationExecutor<Contract> {

    @Override
    @EntityGraph(attributePaths = {"counterparty", "department", "approvedBy"})
    Optional<Contract> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"counterparty", "department", "approvedBy"})
    Page<Contract> findAll(Specification<Contract> specification, Pageable pageable);

    boolean existsByExternalContractNoIgnoreCase(String externalContractNo);

    Optional<Contract> findByExternalContractNoIgnoreCase(String externalContractNo);
}
