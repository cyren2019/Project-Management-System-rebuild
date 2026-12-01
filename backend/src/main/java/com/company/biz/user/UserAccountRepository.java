package com.company.biz.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    @EntityGraph(attributePaths = {
        "departmentMemberships",
        "departmentMemberships.department",
        "businessRoles",
        "businessRoles.department"
    })
    Optional<UserAccount> findByUsername(String username);

    @EntityGraph(attributePaths = {
        "departmentMemberships",
        "departmentMemberships.department",
        "businessRoles",
        "businessRoles.department"
    })
    Optional<UserAccount> findWithAccessById(Long id);

    @EntityGraph(attributePaths = {
        "departmentMemberships",
        "departmentMemberships.department",
        "businessRoles",
        "businessRoles.department"
    })
    List<UserAccount> findAllByOrderByUsernameAsc();

    boolean existsByUsername(String username);

    long countBySystemAdminTrue();
}
