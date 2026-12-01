package com.company.biz.bootstrap;

import com.company.biz.user.UserAccount;
import com.company.biz.user.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true", matchIfMissing = true)
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public BootstrapAdminRunner(
        UserAccountRepository userRepository,
        PasswordEncoder passwordEncoder,
        @Value("${app.bootstrap-admin.username}") String username,
        @Value("${app.bootstrap-admin.password}") String password
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username.trim();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByUsername(username)) {
            return;
        }
        if (password.length() < 12) {
            throw new IllegalStateException("APP_BOOTSTRAP_ADMIN_PASSWORD 至少需要 12 位");
        }
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setDisplayName("系统管理员");
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setSystemAdmin(true);
        user.setMustChangePassword(true);
        userRepository.save(user);
        log.warn("Created bootstrap system administrator '{}'; change its password at first login.", username);
    }
}
