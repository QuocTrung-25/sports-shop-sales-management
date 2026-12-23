package com.sportstore.user;

import java.util.List;
import java.util.Set;

import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserManagementService {

    private static final Set<String> ALLOWED_ROLES = Set.of("ROLE_ADMIN", "ROLE_SELLER", "ROLE_CUSTOMER");

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserManagementService(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserSummary> listUsers() {
        return users.findAll().stream()
                .map(UserSummary::from)
                .toList();
    }

    @Transactional
    public UserSummary createUser(CreateUserRequest request) {
        if (request == null || request.username() == null || request.username().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên đăng nhập là bắt buộc.");
        }
        if (request.email() == null || request.email().isBlank()
                || request.fullName() == null || request.fullName().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email và họ tên là bắt buộc.");
        }
        if (request.password() == null || request.password().length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mật khẩu phải có ít nhất 6 ký tự.");
        }
        String role = request.role() != null ? request.role().trim().toUpperCase() : "";
        if (!ALLOWED_ROLES.contains(role)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Vai trò không hợp lệ. Chỉ chấp nhận: ROLE_ADMIN, ROLE_SELLER, ROLE_CUSTOMER.");
        }

        String username = request.username().trim();
        if (users.findByUsername(username).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Tên đăng nhập đã tồn tại: " + username);
        }
        String email = request.email().trim();
        if (users.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Email đã được sử dụng.");
        }

        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() != null && !request.phone().isBlank() ? request.phone().trim() : null);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setEnabled(true);

        return UserSummary.from(users.save(user));
    }

    @Transactional
    public UserSummary updateUserStatus(Long id, Boolean enabled) {
        if (enabled == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Trạng thái enabled là bắt buộc.");
        }
        UserAccount user = users.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản với ID: " + id));
        user.setEnabled(enabled);
        return UserSummary.from(users.save(user));
    }

    public record CreateUserRequest(String username, String email, String fullName, String phone, String password, String role) {}

    public record UserSummary(Long id, String username, String role, boolean enabled) {
        public static UserSummary from(UserAccount user) {
            return new UserSummary(user.getId(), user.getUsername(), user.getRole(), user.isEnabled());
        }
    }
}
