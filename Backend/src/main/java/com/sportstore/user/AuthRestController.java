package com.sportstore.user;

import com.sportstore.config.JwtTokenService;
import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private final UserAccountRepository users;
    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthRestController(UserAccountRepository users,
                              CustomerRepository customers,
                              PasswordEncoder passwordEncoder,
                              JwtTokenService jwtTokenService) {
        this.users = users;
        this.customers = customers;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody AuthRequest request) {
        if (request == null || request.username() == null || request.password() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return users.findByUsername(request.username().trim())
                .filter(user -> user.isEnabled() && passwordEncoder.matches(request.password(), user.getPasswordHash()))
                .map(user -> ResponseEntity.ok(new AuthResponse(
                        jwtTokenService.generateToken(user), user.getUsername(), user.getRole())))
                .orElse(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest request) {
        if (request == null || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().length() < 6
                || request.email() == null || request.email().isBlank()
                || request.fullName() == null || request.fullName().isBlank()
                || request.phone() == null || request.phone().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        String username = request.username().trim();
        String email = request.email().trim();
        if (users.findByUsername(username).isPresent() || users.findByEmail(email).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone().trim());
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
                .body(new AuthResponse(jwtTokenService.generateToken(user), user.getUsername(), user.getRole()));
    }

    public record AuthRequest(String username, String password) {}
    public record RegisterRequest(String username, String password, String fullName, String phone, String email) {}
    public record AuthResponse(String token, String username, String role) {}
}
