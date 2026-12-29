package com.sportstore.user;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public final class AccountPrincipal extends User {
    private final String accountId;

    public AccountPrincipal(UserAccount account) {
        super(account.getUsername(), account.getPasswordHash(), account.isEnabled(), true, true, true,
                List.of(new SimpleGrantedAuthority(account.getRole())));
        this.accountId = account.getId();
    }

    public String accountId() { return accountId; }

    public static Optional<AccountPrincipal> from(Principal principal) {
        if (principal instanceof Authentication session && session.isAuthenticated()
                && session.getPrincipal() instanceof AccountPrincipal account) {
            return Optional.of(account);
        }
        return Optional.empty();
    }

    public boolean matches(UserAccount account) {
        return accountId.equals(account.getId()) && getUsername().equals(account.getUsername()) && account.isEnabled()
                && getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals(account.getRole()));
    }
}
