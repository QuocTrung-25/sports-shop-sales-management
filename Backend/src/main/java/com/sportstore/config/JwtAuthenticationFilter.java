package com.sportstore.config;

import java.io.IOException;

import com.sportstore.user.AccountPrincipal;
import com.sportstore.user.UserAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;
    private final UserAccountRepository users;

    public JwtAuthenticationFilter(JwtTokenService jwtTokenService, UserAccountRepository users) {
        this.jwtTokenService = jwtTokenService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            jwtTokenService.parseAndValidate(token).ifPresent(claims ->
                    users.findByUsername(claims.username())
                            .filter(user -> user.isEnabled())
                            .ifPresent(user -> {
                                var account = new AccountPrincipal(user);
                                account.eraseCredentials();
                                var auth = new UsernamePasswordAuthenticationToken(
                                        account,
                                        null,
                                        account.getAuthorities()
                                );
                                SecurityContextHolder.getContext().setAuthentication(auth);
                            })
            );
        }
        filterChain.doFilter(request, response);
    }
}
