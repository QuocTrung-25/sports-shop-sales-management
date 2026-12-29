package com.sportstore.config;

import java.util.Set;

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
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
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
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contexts,
                                           UserAccountRepository users) throws Exception {
        AntPathRequestMatcher buyerOrder = new AntPathRequestMatcher("/api/orders", "POST");
        AntPathRequestMatcher readBuyerOrder = new AntPathRequestMatcher("/api/orders/*", "GET");
        AntPathRequestMatcher cancelBuyerOrder = new AntPathRequestMatcher("/api/orders/*/cancel", "PATCH");
        AntPathRequestMatcher buyerPayment = new AntPathRequestMatcher("/api/orders/*/payments", "POST");
        AntPathRequestMatcher reviewWrite = new AntPathRequestMatcher("/api/orders/*/reviews", "POST");
        AntPathRequestMatcher reviewProducts = new AntPathRequestMatcher("/api/orders/*/review-products", "GET");
        AntPathRequestMatcher buyerCart = new AntPathRequestMatcher("/api/cart/**");
        AntPathRequestMatcher buyerFavorites = new AntPathRequestMatcher("/api/favorites/**");
        AntPathRequestMatcher buyerMessages = new AntPathRequestMatcher("/api/orders/*/messages");
        AntPathRequestMatcher sepayBuyer = new AntPathRequestMatcher("/api/orders/*/payments/sepay/**", "POST");
        AntPathRequestMatcher sepayCheckout = new AntPathRequestMatcher("/api/payments/sepay/checkouts/**", "POST");
        AntPathRequestMatcher sellerOrders = new AntPathRequestMatcher("/api/seller/orders/**");
        AntPathRequestMatcher staffSupport = new AntPathRequestMatcher("/api/seller/order-support/**");
        AntPathRequestMatcher createCustomer = new AntPathRequestMatcher("/api/customers", "POST");
        AntPathRequestMatcher admin = new AntPathRequestMatcher("/api/admin/**");
        OrRequestMatcher catalogWrite = new OrRequestMatcher(
                new AntPathRequestMatcher("/api/products", "POST"),
                new AntPathRequestMatcher("/api/products/*", "PUT"),
                new AntPathRequestMatcher("/api/products/*", "DELETE"));
        AntPathRequestMatcher inventoryWrite = new AntPathRequestMatcher("/api/inventory/*", "PUT");
        AuthorizationManager<RequestAuthorizationContext> buyerRole = activeRole(users,
                Set.of(AccountRole.ROLE_CUSTOMER.name()));
        AuthorizationManager<RequestAuthorizationContext> adminRole = activeRole(users,
                Set.of(AccountRole.ROLE_ADMIN.name()));
        AuthorizationManager<RequestAuthorizationContext> staffRole = activeRole(users,
                Set.of(AccountRole.ROLE_ADMIN.name(), AccountRole.ROLE_SELLER.name()));
        return http
                .cors(Customizer.withDefaults())
                .securityContext(context -> context.securityContextRepository(contexts))
                .csrf(csrf -> csrf.requireCsrfProtectionMatcher(new OrRequestMatcher(
                        new AntPathRequestMatcher("/api/auth/login", "POST"),
                        new AntPathRequestMatcher("/api/auth/register", "POST"),
                        new AntPathRequestMatcher("/api/auth/logout", "POST"),
                        new AntPathRequestMatcher("/api/auth/password", "PATCH"),
                        new AntPathRequestMatcher("/api/auth/profile", "PATCH"),
                        buyerOrder, cancelBuyerOrder, buyerPayment, reviewWrite, createCustomer, catalogWrite, inventoryWrite,
                        new AndRequestMatcher(admin, CsrfFilter.DEFAULT_CSRF_MATCHER),
                        new AndRequestMatcher(buyerMessages, CsrfFilter.DEFAULT_CSRF_MATCHER),
                        new AndRequestMatcher(staffSupport, CsrfFilter.DEFAULT_CSRF_MATCHER),
                        new AndRequestMatcher(sellerOrders, CsrfFilter.DEFAULT_CSRF_MATCHER), sepayBuyer, sepayCheckout,
                        new AndRequestMatcher(buyerCart, CsrfFilter.DEFAULT_CSRF_MATCHER),
                        new AndRequestMatcher(buyerFavorites, CsrfFilter.DEFAULT_CSRF_MATCHER))))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/auth/session", "/api/auth/profile", "/api/auth/password").authenticated()
                        .requestMatchers(admin, catalogWrite, inventoryWrite).access(adminRole)
                        .requestMatchers(buyerOrder, readBuyerOrder, cancelBuyerOrder, buyerPayment, reviewWrite, reviewProducts, buyerCart)
                        .access(buyerRole)
                        .requestMatchers(buyerMessages, buyerFavorites, sepayBuyer, sepayCheckout).access(buyerRole)
                        .requestMatchers(staffSupport, sellerOrders).access(staffRole)
                        .requestMatchers("/api/customers", "/api/customers/**", "/api/inventory").access(staffRole)
                        .anyRequest().permitAll())
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .build();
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
