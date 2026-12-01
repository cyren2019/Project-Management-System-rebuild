package com.company.biz.auth;

import com.company.biz.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(
        AuthService authService,
        SecurityContextRepository securityContextRepository
    ) {
        this.authService = authService;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    CurrentUserResponse login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        Authentication authentication = authService.login(request);
        if (servletRequest.getSession(false) != null) {
            servletRequest.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, servletRequest, servletResponse);
        AppUserPrincipal principal = (AppUserPrincipal) authentication.getPrincipal();
        return authService.currentUser(principal.id());
    }

    @GetMapping("/me")
    CurrentUserResponse me(@AuthenticationPrincipal AppUserPrincipal principal) {
        return authService.currentUser(principal.id());
    }

    @PutMapping("/password")
    ResponseEntity<Void> changePassword(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @Valid @RequestBody ChangePasswordRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        authService.changePassword(principal, request);
        SecurityContext context = SecurityContextHolder.getContext();
        new SecurityContextLogoutHandler().logout(servletRequest, servletResponse, context.getAuthentication());
        HttpSession session = servletRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(
        @AuthenticationPrincipal AppUserPrincipal principal,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        authService.recordLogout(principal);
        new SecurityContextLogoutHandler().logout(
            servletRequest,
            servletResponse,
            SecurityContextHolder.getContext().getAuthentication()
        );
        return ResponseEntity.noContent().build();
    }
}
