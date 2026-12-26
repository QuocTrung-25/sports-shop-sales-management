package com.sportstore.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.sportstore.user.UserManagementService.Registration;

@Component
@ConditionalOnProperty(name = "sportstore.seed-demo", havingValue = "true")
public class UserDataInitializer {

    @Bean
    CommandLineRunner seedUsers(UserAccountRepository users, PasswordEncoder encoder,
                                UserManagementService userManagement) {
        return args -> {
            seed(users, encoder, "admin", "123456", AccountRole.ROLE_ADMIN);
            seed(users, encoder, "seller", "123456", AccountRole.ROLE_SELLER);
            if (users.findByUsername("customer").isEmpty()) {
                userManagement.registerCustomer(new Registration("customer", "123456", "customer@example.invalid",
                        "Khách hàng mẫu", "0000000000"));
            }
        };
    }

    private void seed(UserAccountRepository users, PasswordEncoder encoder,
                      String username, String password, AccountRole role) {
        if (users.findByUsername(username).isPresent()) return;
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setEmail(username + "@example.invalid");
        user.setFullName(username);
        user.setPasswordHash(encoder.encode(password));
        user.setRole(role.name());
        users.save(user);
    }
}
