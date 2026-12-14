package com.sportstore.user;

import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private final UserAccountRepository users;
    private final CustomerRepository customers;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthRestController(UserAccountRepository users, CustomerRepository customers) {
        this.users = users;
        this.customers = customers;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody AuthRequest request) {
        return users.findByUsername(request.username())
                .filter(user -> user.isEnabled() && passwordEncoder.matches(request.password(), user.getPasswordHash()))
                .map(user -> ResponseEntity.ok(new AuthResponse(
                        "demo-" + user.getId(), user.getUsername(), user.getRole())))
                .orElse(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest request) {
        if (request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().length() < 6) {
            return ResponseEntity.badRequest().build();
        }
        if (users.findByUsername(request.username()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        UserAccount user = new UserAccount();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole("ROLE_CUSTOMER");
        user = users.save(user);

        Customer customer = new Customer();
        customer.setName(request.fullName());
        customer.setPhone(request.phone());
        customer.setTier("STANDARD");
        customer.setUserId(user.getId());
        customers.save(customer);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse("demo-" + user.getId(), user.getUsername(), user.getRole()));
    }

    public record AuthRequest(String username, String password) {}
    public record RegisterRequest(String username, String password, String fullName, String phone) {}
    public record AuthResponse(String token, String username, String role) {}
}
