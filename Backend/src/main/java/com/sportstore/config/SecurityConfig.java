package com.sportstore.config;

import java.util.Set;

import jakarta.servlet.DispatcherType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.core.annotation.Order;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import com.sportstore.user.UserAccountRepository;
import com.sportstore.user.AccountRole;
import com.sportstore.user.UserAccount;
import com.sportstore.user.AccountPrincipal;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserAccountRepository users, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setPasswordEncoder(encoder);
        provider.setUserDetailsService(username -> users.findByUsernameIgnoreCase(username)
                .map(AccountPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException(username)));
        return new ProviderManager(provider);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    FilterRegistrationBean<JwtAuthenticationFilter> jwtRegistration(JwtAuthenticationFilter jwt) {
        var registration = new FilterRegistrationBean<>(jwt);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    @Order(1)
    SecurityFilterChain bearerSecurity(HttpSecurity http, JwtAuthenticationFilter jwt,
                                       UserAccountRepository users) throws Exception {
        http.securityMatcher(request -> {
                    String header = request.getHeader("Authorization");
                    return header != null && header.startsWith("Bearer ");
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class);
        return configureAccess(http, users).build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain browserSecurity(HttpSecurity http, SecurityContextRepository contexts,
                                        UserAccountRepository users) throws Exception {
        http.securityContext(context -> context.securityContextRepository(contexts))
                .csrf(csrf -> csrf.requireCsrfProtectionMatcher(request -> {
                    if (!CsrfFilter.DEFAULT_CSRF_MATCHER.matches(request)) return false;
                    String path = request.getServletPath();
                    if (path.isEmpty()) path = request.getRequestURI().substring(request.getContextPath().length());
                    if (path.equals("/api/payments/sepay/ipn") && request.getMethod().equals("POST")) return false;
                    boolean credentials = path.equals("/api/auth/login") || path.equals("/api/auth/register");
                    return !credentials || "session".equals(request.getHeader("X-Auth-Mode"));
                }))
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));
        return configureAccess(http, users).build();
    }

    private HttpSecurity configureAccess(HttpSecurity http, UserAccountRepository users) throws Exception {
        var buyer = activeRole(users, Set.of(AccountRole.ROLE_CUSTOMER.name()));
        var admin = activeRole(users, Set.of(AccountRole.ROLE_ADMIN.name()));
        var staff = activeRole(users, Set.of(AccountRole.ROLE_ADMIN.name(), AccountRole.ROLE_SELLER.name()));
        return http.cors(Customizer.withDefaults())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(rules -> rules
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/register", "/api/auth/csrf").permitAll()
                        .requestMatchers("/api/auth/session", "/api/auth/profile", "/api/auth/password").authenticated()
                        .requestMatchers(request -> {
                            String path = request.getRequestURI().substring(request.getContextPath().length());
                            return HttpMethod.GET.matches(request.getMethod())
                                    && (path.equals("/api/products") || path.startsWith("/api/products/"));
                        }).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/sports", "/api/brands", "/images/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/payments/sepay/ipn").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/payments/sepay/return").permitAll()
                        .requestMatchers("/api/cart/**", "/api/favorites/**", "/api/orders/*/messages",
                                "/api/orders/*/reviews", "/api/orders/*/review-products",
                                "/api/orders/*/payments/sepay/**", "/api/payments/sepay/checkouts/**").access(buyer)
                        .requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/*/payments").access(buyer)
                        .requestMatchers(HttpMethod.PATCH, "/api/orders/*/cancel").access(buyer)
                        .requestMatchers(HttpMethod.GET, "/api/orders/me").access(buyer)
                        .requestMatchers(HttpMethod.GET, "/api/orders/*").authenticated()
                        .requestMatchers("/api/admin/**", "/api/inventory-imports/**").access(admin)
                        .requestMatchers(HttpMethod.POST, "/api/products").access(admin)
                        .requestMatchers(HttpMethod.PUT, "/api/products/**").access(admin)
                        .requestMatchers(HttpMethod.DELETE, "/api/products/**").access(admin)
                        .requestMatchers("/api/uploads/images/**", "/api/seller/**").access(staff)
                        .requestMatchers(HttpMethod.PUT, "/api/inventory/**").access(staff)
                        .requestMatchers("/api/orders/**", "/api/customers/**", "/api/seller/**").access(staff)
                        .requestMatchers(HttpMethod.GET, "/api/inventory/**").access(admin)
                        .anyRequest().authenticated());
    }

    private static AuthorizationManager<RequestAuthorizationContext> activeRole(UserAccountRepository users,
                                                                                Set<String> allowedRoles) {
        return (currentAuthentication, context) -> {
            Authentication session = currentAuthentication.get();
            var principal = AccountPrincipal.from(session).orElse(null);
            if (principal == null) return new AuthorizationDecision(false);
            String role = session.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                    .filter(allowedRoles::contains).findFirst().orElse(null);
            boolean allowed = role != null && users.findById(principal.accountId())
                    .filter(principal::matches)
                    .map(UserAccount::getRole)
                    .filter(role::equals).isPresent();
            return new AuthorizationDecision(allowed);
        };
    }
}
