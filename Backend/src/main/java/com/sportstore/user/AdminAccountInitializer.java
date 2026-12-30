package com.sportstore.user;

import com.sportstore.user.UserManagementService.Registration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Configuration
@ConditionalOnProperty(name = "sportstore.bootstrap-admin.enabled", havingValue = "true")
public class AdminAccountInitializer {
    @Bean
    @Order(0)
    CommandLineRunner bootstrapAdmin(UserAccountRepository users, UserManagementService userManagement,
                                     @Value("${sportstore.bootstrap-admin.username:admin}") String username,
                                     @Value("${sportstore.bootstrap-admin.email:}") String email,
                                     @Value("${sportstore.bootstrap-admin.password:}") String password) {
        return args -> {
            AccountRole role = AccountRole.ROLE_ADMIN;
            if (users.existsByRole(role.name())) return;
            if (password.length() < 12) throw new IllegalArgumentException("Mật khẩu Admin cần ít nhất 12 ký tự.");
            try {
                userManagement.createAccount(new Registration(username, password, email, "Quản trị viên", null), role);
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode() == HttpStatus.CONFLICT && users.existsByRole(role.name())) return;
                throw exception;
            }
        };
    }
}
