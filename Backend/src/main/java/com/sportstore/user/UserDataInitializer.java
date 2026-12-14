package com.sportstore.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class UserDataInitializer {

    @Bean
    CommandLineRunner seedUsers(UserAccountRepository users) {
        return args -> {
            BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
            seed(users, encoder, "admin", "123456", "ROLE_ADMIN");
            seed(users, encoder, "seller", "123456", "ROLE_SELLER");
            seed(users, encoder, "customer", "123456", "ROLE_CUSTOMER");
        };
    }

    private void seed(UserAccountRepository users, BCryptPasswordEncoder encoder,
                      String username, String password, String role) {
        if (users.findByUsername(username).isPresent()) return;
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPasswordHash(encoder.encode(password));
        user.setRole(role);
        users.save(user);
    }
}
