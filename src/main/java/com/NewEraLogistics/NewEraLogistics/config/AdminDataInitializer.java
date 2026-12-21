package com.NewEraLogistics.NewEraLogistics.config;

import com.NewEraLogistics.NewEraLogistics.entity.AdminUser;
import com.NewEraLogistics.NewEraLogistics.repository.AdminUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provisions the single initial administrator account from environment variables
 * when no administrator account exists yet.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminDataInitializer implements ApplicationRunner {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:}")
    private String initialUsername;

    @Value("${app.admin.password:}")
    private String initialPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminUserRepository.count() > 0) {
            log.info("Administrator account already exists. Skipping initial admin provisioning.");
            return;
        }

        String username = initialUsername == null ? "" : initialUsername.trim();
        String password = initialPassword == null ? "" : initialPassword;

        if (username.isEmpty() || password.isEmpty()) {
            log.warn(
                    "No administrator account exists in the database and ADMIN_USERNAME / ADMIN_PASSWORD "
                            + "environment variables are not set. Set both variables and restart to provision the initial admin."
            );
            return;
        }

        if (password.length() < 8) {
            log.warn("ADMIN_PASSWORD is shorter than 8 characters. Please use a stronger password in production.");
        }

        AdminUser admin = AdminUser.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(password))
                .build();

        adminUserRepository.save(admin);
        log.info("Initial administrator account '{}' provisioned successfully.", username);
    }
}
