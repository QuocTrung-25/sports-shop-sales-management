package com.sportstore.user;

import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriUtils;

@Service
public class UserManagementService {
    public static final String EXPECTED_ACCOUNT_HEADER = "X-Expected-Account";
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private final UserAccountRepository users;
    private final CustomerRepository customers;
    private final PasswordEncoder passwords;
    private final TransactionTemplate transactions;

    public UserManagementService(UserAccountRepository users, CustomerRepository customers, PasswordEncoder passwords,
                                 PlatformTransactionManager transactionManager) {
        this.users = users;
        this.customers = customers;
        this.passwords = passwords;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.length() <= 150 && EMAIL.matcher(email).matches();
    }

    public UserAccount requireBuyer(Long accountId) {
        return requireActiveBuyer(users.findById(accountId));
    }

    public static Long requireSessionAccount(Principal principal, String expectedAccount) {
        AccountPrincipal account = AccountPrincipal.from(principal).orElseThrow(UserManagementService::expiredSession);
        try {
            if (expectedAccount == null || account.getUsername().equals(UriUtils.decode(expectedAccount, StandardCharsets.UTF_8))) {
                return account.accountId();
            }
        } catch (IllegalArgumentException invalidHeader) {
            // Treat an invalid account header like any other session mismatch.
        }
        throw expiredSession();
    }

    private static ResponseStatusException expiredSession() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã thay đổi.");
    }

    public UserAccount lockBuyer(Long accountId) {
        return requireActiveBuyer(users.lockById(accountId));
    }

    private static UserAccount requireActiveBuyer(Optional<UserAccount> account) {
        return account.filter(user -> user.isEnabled() && AccountRole.ROLE_CUSTOMER.name().equals(user.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    public UserAccount registerCustomer(Registration request) {
        return createAccount(request, AccountRole.ROLE_CUSTOMER);
    }

    public UserAccount createAccount(Registration request, AccountRole role) {
        String username = strip(request.username());
        String email = strip(request.email()).toLowerCase(Locale.ROOT);
        String fullName = strip(request.fullName());
        String phone = strip(request.phone());
        String password = request.password();
        boolean buyer = role == AccountRole.ROLE_CUSTOMER;
        validateProfile(username, email, fullName, phone, buyer);
        validateNewPassword(password, role);
        checkRegistrationConflict(username, email, phone, buyer);
        String passwordHash = passwords.encode(password);
        try {
            return transactions.execute(status -> saveAccount(username, email, fullName, phone, passwordHash, role));
        } catch (DataIntegrityViolationException exception) {
            checkRegistrationConflict(username, email, phone, buyer);
            throw exception;
        }
    }

    @Transactional
    public void changePassword(Long accountId, String currentPassword, String newPassword) {
        UserAccount user = users.lockById(accountId).filter(UserAccount::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!validPasswordLength(currentPassword) || !passwords.matches(currentPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu hiện tại không đúng.");
        }
        validateNewPassword(newPassword, AccountRole.valueOf(user.getRole()));
        if (currentPassword.equals(newPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu mới phải khác mật khẩu hiện tại.");
        }
        user.setPasswordHash(passwords.encode(newPassword));
    }

    public UserAccount updateProfile(AccountPrincipal principal, ProfileUpdate request) {
        String username = strip(request.username());
        String email = strip(request.email()).toLowerCase(Locale.ROOT);
        String fullName = strip(request.fullName());
        String phone = strip(request.phone());
        Long accountId = principal.accountId();
        boolean buyer = principal.getAuthorities().stream()
                .anyMatch(authority -> AccountRole.ROLE_CUSTOMER.name().equals(authority.getAuthority()));
        validateProfile(username, email, fullName, phone, buyer);

        try {
            return transactions.execute(status -> {
                UserAccount user = users.lockById(accountId).filter(principal::matches)
                        .orElseThrow(UserManagementService::expiredSession);
                checkProfileConflict(accountId, username, email, phone, buyer);
                user.setUsername(username);
                user.setEmail(email);
                user.setFullName(fullName);
                user.setPhone(phone.isEmpty() ? null : phone);
                if (buyer) {
                    customers.findByUserId(accountId).ifPresent(customer -> {
                        customer.setFullName(fullName);
                        customer.setPhone(phone);
                    });
                }
                users.flush();
                return user;
            });
        } catch (DataIntegrityViolationException exception) {
            checkProfileConflict(accountId, username, email, phone, buyer);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Không thể lưu vì thông tin tài khoản đã được sử dụng.");
        }
    }

    private static void validateNewPassword(String password, AccountRole role) {
        int minimumPasswordLength = 6;
        if (!validPasswordLength(password) || password.length() < minimumPasswordLength) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Mật khẩu cần ít nhất " + minimumPasswordLength + " ký tự và tối đa 72 byte UTF-8.");
        }
    }

    private UserAccount saveAccount(String username, String email, String fullName, String phone,
                                    String passwordHash, AccountRole role) {
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPhone(phone.isEmpty() ? null : phone);
        user.setPasswordHash(passwordHash);
        user.setRole(role.name());
        users.saveAndFlush(user);

        if (role == AccountRole.ROLE_CUSTOMER) {
            Customer customer = new Customer();
            customer.setFullName(fullName);
            customer.setPhone(phone);
            customer.setUserId(user.getId());
            customers.save(customer);
        }
        return user;
    }

    private void checkRegistrationConflict(String username, String email, String phone, boolean buyer) {
        if (users.findByUsernameIgnoreCase(username).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên đăng nhập này đã được sử dụng.");
        }
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email này đã được sử dụng.");
        }
        if (buyer && customers.existsByPhone(phone)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số điện thoại này đã được sử dụng.");
        }
    }

    private void checkProfileConflict(Long accountId, String username, String email, String phone, boolean buyer) {
        if (users.findByUsernameIgnoreCase(username).filter(other -> !accountId.equals(other.getId())).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tên đăng nhập này đã được sử dụng.");
        }
        if (users.existsByEmailIgnoreCaseAndIdNot(email, accountId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email này đã được sử dụng.");
        }
        if (buyer && customers.findByPhone(phone).filter(customer -> !accountId.equals(customer.getUserId())).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số điện thoại này đã được sử dụng.");
        }
    }

    private static void validateProfile(String username, String email, String fullName, String phone, boolean buyer) {
        if (username.length() < 4 || username.length() > 100 || fullName.isEmpty() || fullName.length() > 150
                || !isValidEmail(email) || phone.length() > 20 || (buyer && phone.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng kiểm tra thông tin tài khoản.");
        }
    }

    static String strip(String value) {
        return value == null ? "" : value.strip();
    }

    static boolean validPasswordLength(String password) {
        return password != null && !password.isEmpty() && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Transactional(readOnly = true)
    public List<UserSummary> listUsers() {
        return users.findAll().stream().map(UserSummary::from).toList();
    }

    public UserSummary createUser(CreateUserRequest request) {
        AccountRole role;
        try {
            role = AccountRole.valueOf(strip(request.role()).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vai trò không hợp lệ.");
        }
        return UserSummary.from(createAccount(new Registration(request.username(), request.password(),
                request.email(), request.fullName(), request.phone()), role));
    }

    @Transactional
    public UserSummary updateUserStatus(Long id, Boolean enabled) {
        if (enabled == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu trạng thái tài khoản.");
        UserAccount user = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!enabled && AccountRole.ROLE_ADMIN.name().equals(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Không thể khóa tài khoản quản trị viên.");
        }
        user.setEnabled(enabled);
        return UserSummary.from(user);
    }

    public record CreateUserRequest(String username, String email, String fullName, String phone, String password, String role) {}
    public record UserSummary(Long id, String username, String role, boolean enabled) {
        static UserSummary from(UserAccount user) {
            return new UserSummary(user.getId(), user.getUsername(), user.getRole(), user.isEnabled());
        }
    }

    public record Registration(String username, String password, String email, String fullName, String phone) {}
    public record ProfileUpdate(String username, String fullName, String email, String phone) {}
}
