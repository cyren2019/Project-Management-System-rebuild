package com.company.biz.project;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectTypeRepository extends JpaRepository<ProjectTypeDefinition, String> {

    List<ProjectTypeDefinition> findAllByOrderBySortOrderAsc();

    Optional<ProjectTypeDefinition> findByNameIgnoreCase(String name);
}
