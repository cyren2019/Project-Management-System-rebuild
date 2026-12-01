package com.company.biz.department;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByCode(String code);

    boolean existsByName(String name);

    Optional<Department> findByCode(String code);

    List<Department> findAllByOrderByCodeAsc();
}
