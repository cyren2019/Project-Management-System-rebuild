package com.company.biz.user;

import com.company.biz.security.AppUserPrincipal;
import com.company.biz.security.BusinessAccessService;
import java.util.Comparator;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user-options")
public class UserOptionController {

    private final UserAccountRepository repository;
    private final BusinessAccessService accessService;

    public UserOptionController(
        UserAccountRepository repository,
        BusinessAccessService accessService
    ) {
        this.repository = repository;
        this.accessService = accessService;
    }

    @GetMapping
    List<UserOptionResponse> list(
        @AuthenticationPrincipal AppUserPrincipal principal,
        @RequestParam Long departmentId
    ) {
        UserAccount actor = accessService.requireBusinessUser(principal.id());
        accessService.requireRead(actor, departmentId);
        return repository.findAllByOrderByUsernameAsc().stream()
            .filter(UserAccount::isEnabled)
            .filter(user -> accessService.belongsToDepartment(user, departmentId))
            .sorted(Comparator.comparing(UserAccount::getDisplayName))
            .map(user -> new UserOptionResponse(user.getId(), user.getDisplayName(), user.getUsername()))
            .toList();
    }
}
