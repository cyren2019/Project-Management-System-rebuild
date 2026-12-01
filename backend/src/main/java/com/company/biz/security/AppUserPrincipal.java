package com.company.biz.security;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AppUserPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final String displayName;
    private final boolean enabled;
    private final boolean systemAdmin;
    private final boolean mustChangePassword;
    private final List<GrantedAuthority> authorities;

    public AppUserPrincipal(
        Long id,
        String username,
        String password,
        String displayName,
        boolean enabled,
        boolean systemAdmin,
        boolean mustChangePassword,
        List<GrantedAuthority> authorities
    ) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.displayName = displayName;
        this.enabled = enabled;
        this.systemAdmin = systemAdmin;
        this.mustChangePassword = mustChangePassword;
        this.authorities = List.copyOf(authorities);
    }

    public Long id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public boolean systemAdmin() {
        return systemAdmin;
    }

    public boolean mustChangePassword() {
        return mustChangePassword;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
