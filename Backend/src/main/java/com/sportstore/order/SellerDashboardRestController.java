package com.sportstore.order;

import java.security.Principal;

import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seller/dashboard")
@PreAuthorize("hasAnyRole('SELLER', 'ADMIN')")
public class SellerDashboardRestController {

    private final SellerDashboardService dashboard;
    private final UserAccountRepository accounts;

    public SellerDashboardRestController(SellerDashboardService dashboard, UserAccountRepository accounts) {
        this.dashboard = dashboard;
        this.accounts = accounts;
    }

    @GetMapping
    public SellerDashboardResponse get(Principal principal) {
        Long accountId = accounts.findByUsername(principal.getName()).filter(UserAccount::isEnabled)
                .map(UserAccount::getId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN));
        return dashboard.getDashboard(accountId);
    }
}
