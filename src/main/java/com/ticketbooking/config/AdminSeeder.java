package com.ticketbooking.config;

import com.ticketbooking.entity.User;
import com.ticketbooking.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Seeds a default ADMIN user on application startup if none exists.
 * Uses the live PasswordEncoder so the hash is guaranteed correct.
 */
@Component
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.findByEmail("admin@tickethub.com").isEmpty()) {
            User admin = new User();
            admin.setUsername("admin");
            admin.setEmail("admin@tickethub.com");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setRole(User.Role.ADMIN);
            admin.setOtpVerified(true);
            admin.setEnabled(true);
            userRepository.save(admin);
            log.info("✅ Default admin user created: admin@tickethub.com / admin123");
        } else {
            // ensure existing admin row has correct hash and flags
            userRepository.findByEmail("admin@tickethub.com").ifPresent(admin -> {
                admin.setPassword(passwordEncoder.encode("admin123"));
                admin.setOtpVerified(true);
                admin.setEnabled(true);
                admin.setRole(User.Role.ADMIN);
                userRepository.save(admin);
                log.info("✅ Admin user refreshed with new password hash.");
            });
        }
    }
}
