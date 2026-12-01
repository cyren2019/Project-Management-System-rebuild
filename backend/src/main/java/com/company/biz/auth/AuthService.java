package com.company.biz.auth;

import com.company.biz.audit.AuditService;
import com.company.biz.common.ApiException;
import com.company.biz.security.AppUserPrincipal;
import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserAccountRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final int maxFailedAttempts;
    private final Duration lockDuration;

    public AuthService(
        UserAccountRepository userRepository,
        AuthenticationManager authenticationManager,
        PasswordEncoder passwordEncoder,
        AuditService auditService,
        @Value("${app.auth.max-failed-attempts:5}") int maxFailedAttempts,
        @Value("${app.auth.lock-duration:15m}") Duration lockDuration
    ) {
        this.userRepository = userRepository;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockDuration = lockDuration;
    }

    public Authentication login(LoginRequest request) {
        String username = request.username().trim();
        UserAccount user = userRepository.findByUsername(username).orElse(null);
        Instant now = Instant.now();
        if (user == null || !user.isEnabled()) {
            auditService.record(
                user == null ? null : user.getId(),
                "LOGIN_FAILED",
                "USER",
                user == null ? username : user.getId(),
                null,
                null,
                "账号或密码错误"
            );
            throw invalidCredentials();
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "账号已临时锁定，请稍后再试");
        }
        if (user.getLockedUntil() != null) {
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
            userRepository.save(user);
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, request.password())
            );
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
            auditService.record(user.getId(), "LOGIN_SUCCEEDED", "USER", user.getId(), null, null, null);
            return authentication;
        } catch (AuthenticationException exception) {
            int failedAttempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(failedAttempts);
            if (failedAttempts >= maxFailedAttempts) {
                user.setLockedUntil(now.plus(lockDuration));
            }
            userRepository.save(user);
            auditService.record(
                user.getId(),
                "LOGIN_FAILED",
                "USER",
                user.getId(),
                null,
                null,
                "账号或密码错误"
            );
            throw invalidCredentials();
        }
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(Long userId) {
        return CurrentUserResponse.from(requireUser(userId));
    }

    @Transactional
    public void changePassword(AppUserPrincipal principal, ChangePasswordRequest request) {
        UserAccount user = requireUser(principal.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_INVALID", "当前密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_UNCHANGED", "新密码不能与当前密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        auditService.record(
            user.getId(),
            "PASSWORD_CHANGED",
            "USER",
            user.getId(),
            null,
            Map.of("mustChangePassword", false),
            null
        );
    }

    public void recordLogout(AppUserPrincipal principal) {
        auditService.record(principal.id(), "LOGOUT", "USER", principal.id(), null, null, null);
    }

    private UserAccount requireUser(Long userId) {
        return userRepository.findWithAccessById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "登录状态已失效"));
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "账号或密码错误");
    }
}
