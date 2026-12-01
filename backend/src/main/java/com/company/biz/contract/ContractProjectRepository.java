package com.company.biz.contract;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContractProjectRepository extends JpaRepository<ContractProjectRelation, Long> {

    @EntityGraph(attributePaths = {"project", "project.department", "project.owner", "project.projectType"})
    List<ContractProjectRelation> findByContractIdOrderByAllocationRatioDesc(Long contractId);

    void deleteByContractId(Long contractId);
}
