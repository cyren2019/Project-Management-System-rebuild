package com.company.biz.project;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

public interface BusinessProjectRepository
    extends JpaRepository<BusinessProject, Long>, JpaSpecificationExecutor<BusinessProject> {

    @Override
    @EntityGraph(attributePaths = {"department", "owner", "projectType"})
    Optional<BusinessProject> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"department", "owner", "projectType"})
    Page<BusinessProject> findAll(Specification<BusinessProject> specification, Pageable pageable);
}
