package com.company.biz.project;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectDepartmentChangeRepository
    extends JpaRepository<ProjectDepartmentChange, Long> {

    @EntityGraph(attributePaths = {"fromDepartment", "toDepartment", "changedBy"})
    List<ProjectDepartmentChange> findByProjectIdOrderByChangedAtDesc(Long projectId);
}
