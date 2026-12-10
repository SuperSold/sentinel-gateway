package com.mubashir.springbootlearning.config;

import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminBootstrapConfig {
    @Bean
    ApplicationRunner bootstrapAdmin(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (email.isBlank() && password.isBlank()) return;
            if (email.isBlank() || password.length() < 16) {
                throw new IllegalStateException("Set both a bootstrap admin email and a password of at least 16 characters");
            }
            String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
            if (users.findByEmail(normalizedEmail).isPresent()) return;
            User admin = new User();
            admin.setName("Sentinel Gateway Administrator");
            admin.setEmail(normalizedEmail);
            admin.setPassword(passwordEncoder.encode(password));
            admin.setRole("ADMIN");
            users.save(admin);
        };
    }
}
