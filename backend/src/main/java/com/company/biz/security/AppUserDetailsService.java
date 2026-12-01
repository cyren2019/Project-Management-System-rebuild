package com.company.biz.security;

import com.company.biz.user.BusinessRoleAssignment;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserAccountRepository userRepository;

    public AppUserDetailsService(UserAccountRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserAccount user = userRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("账号或密码错误"));

        List<GrantedAuthority> authorities = new ArrayList<>();
        if (user.isSystemAdmin()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_SYSTEM_ADMIN"));
        }
        for (BusinessRoleAssignment assignment : user.getBusinessRoles()) {
            Long departmentId = assignment.getDepartment() == null
                ? null
                : assignment.getDepartment().getId();
            switch (assignment.getRole()) {
                case BUSINESS_ADMIN -> authorities.add(new SimpleGrantedAuthority("BUSINESS_ADMIN"));
                case BUSINESS_ENTRY -> authorities.add(
                    new SimpleGrantedAuthority("BUSINESS_ENTRY_DEPT_" + departmentId)
                );
                case DEPARTMENT_HEAD -> authorities.add(
                    new SimpleGrantedAuthority("DEPARTMENT_HEAD_DEPT_" + departmentId)
                );
                case VIEWER -> authorities.add(
                    new SimpleGrantedAuthority(
                        departmentId == null ? "VIEWER_GLOBAL" : "VIEWER_DEPT_" + departmentId
                    )
                );
            }
        }

        return new AppUserPrincipal(
            user.getId(),
            user.getUsername(),
            user.getPasswordHash(),
            user.getDisplayName(),
            user.isEnabled(),
            user.isSystemAdmin(),
            user.isMustChangePassword(),
            authorities
        );
    }
}
