package com.factory.andon.config;

import com.factory.andon.model.AppUser;
import com.factory.andon.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    @Value("${app.seed.admin-password:}") private String adminPassword;
    @Value("${app.seed.user-password:}") private String userPassword;
    @Value("${app.seed.viewer-password:}") private String viewerPassword;

    public DataInitializer(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        create("admin", adminPassword, "ADMIN");
        create("user", userPassword, "USER");
        create("viewer", viewerPassword, "VIEWER");
    }

    private void create(String username, String password, String role) {
        if (password == null || password.isBlank() || users.findByUsername(username).isPresent()) return;
        AppUser u = new AppUser();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        users.save(u);
    }
}
