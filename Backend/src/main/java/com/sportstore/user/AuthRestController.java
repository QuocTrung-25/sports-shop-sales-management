package com.sportstore.user;

import static com.sportstore.user.UserManagementService.strip;
import static com.sportstore.user.UserManagementService.validPasswordLength;

import com.sportstore.user.UserManagementService.Registration;
import com.sportstore.config.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {
    private final UserAccountRepository users;
    private final UserManagementService userManagement;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contexts;
    private final JwtTokenService tokens;

    public AuthRestController(UserAccountRepository users, UserManagementService userManagement,
                              AuthenticationManager authenticationManager, SecurityContextRepository contexts,
                              JwtTokenService tokens) {
        this.users = users;
        this.userManagement = userManagement;
        this.authenticationManager = authenticationManager;
        this.contexts = contexts;
        this.tokens = tokens;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @GetMapping("/session")
    public AuthResponse session(Authentication authentication, HttpServletRequest request) {
        UserAccount user = currentAccount(authentication, request);
        return new AuthResponse(user.getUsername(), user.getRole(), null);
    }

    @GetMapping("/profile")
    public ProfileResponse profile(Authentication authentication, HttpServletRequest request) {
        UserAccount user = currentAccount(authentication, request);
        return new ProfileResponse(user.getUsername(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getRole());
    }

    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(@RequestBody PasswordRequest password, Authentication authentication,
                                               HttpServletRequest request) {
        UserAccount user = currentAccount(authentication, request);
        userManagement.changePassword(user.getUsername(), password.currentPassword(), password.newPassword());
        clearSession(request);
        return ResponseEntity.noContent().build();
    }

    private UserAccount currentAccount(Authentication authentication, HttpServletRequest request) {
        return users.findByUsername(authentication.getName())
                .filter(UserAccount::isEnabled)
                .filter(user -> hasSessionRole(authentication, user.getRole()))
                .orElseThrow(() -> expiredSession(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request, HttpServletRequest servletRequest,
                              HttpServletResponse servletResponse,
                              @RequestHeader(name = "X-Auth-Mode", required = false) String mode) {
        String username = strip(request.username());
        if (username.isEmpty() || username.length() > 100 || !validPasswordLength(request.password())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return signIn(username, request.password(), servletRequest, servletResponse, "session".equals(mode));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody Registration request,
                                                   @RequestHeader(name = "X-Auth-Mode", required = false) String mode) {
        UserAccount user = userManagement.registerCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse(user.getUsername(), user.getRole(), "session".equals(mode) ? null : tokens.generateToken(user)));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> authError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    private AuthResponse signIn(String username, String password, HttpServletRequest request,
                                HttpServletResponse response, boolean sessionMode) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        UserAccount user = users.findByUsername(authentication.getName()).orElseThrow();
        if (!sessionMode) {
            return new AuthResponse(user.getUsername(), user.getRole(), tokens.generateToken(user));
        }
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contexts.saveContext(context, request, response);
        return new AuthResponse(user.getUsername(), user.getRole(), null);
    }

    private static boolean hasSessionRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals(role));
    }

    private static ResponseStatusException expiredSession(HttpServletRequest request) {
        clearSession(request);
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    private static void clearSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
    }

    public record AuthRequest(String username, String password) {}
    public record AuthResponse(String username, String role, String token) {}
    public record ProfileResponse(String username, String fullName, String email, String phone, String role) {}
    public record PasswordRequest(String currentPassword, String newPassword) {}
    public record CsrfResponse(String headerName, String token) {}
}
