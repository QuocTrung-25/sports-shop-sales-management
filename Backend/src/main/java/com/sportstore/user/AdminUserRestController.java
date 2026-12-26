package com.sportstore.user;

import java.util.List;

import com.sportstore.user.UserManagementService.Registration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserRestController {
    private final UserAccountRepository users;
    private final UserManagementService userManagement;

    public AdminUserRestController(UserAccountRepository users, UserManagementService userManagement) {
        this.users = users;
        this.userManagement = userManagement;
    }

    @GetMapping
    public List<UserSummary> listUsers() {
        return users.findAllByOrderByUsernameAsc().stream().map(AdminUserRestController::summary).toList();
    }

    @PostMapping
    public ResponseEntity<UserSummary> createUser(@RequestBody CreateUserRequest request) {
        AccountRole role;
        try {
            role = AccountRole.valueOf(UserManagementService.strip(request.role()));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn vai trò hợp lệ.");
        }
        Registration registration = new Registration(request.username(), request.password(), request.email(),
                request.fullName(), request.phone());
        UserAccount user = userManagement.createAccount(registration, role);
        return ResponseEntity.status(HttpStatus.CREATED).body(summary(user));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> userError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    private static UserSummary summary(UserAccount user) {
        return new UserSummary(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(), user.getRole(),
                user.isEnabled());
    }

    public record CreateUserRequest(String username, String password, String email, String fullName, String phone,
                                    String role) {}
    public record UserSummary(String id, String username, String fullName, String email, String role, boolean enabled) {}
}
