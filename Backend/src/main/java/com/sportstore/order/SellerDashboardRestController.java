package com.sportstore.order;

import java.security.Principal;

import com.sportstore.user.UserManagementService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seller/dashboard")
@PreAuthorize("hasAnyRole('SELLER', 'ADMIN')")
public class SellerDashboardRestController {

    private final SellerDashboardService dashboard;

    public SellerDashboardRestController(SellerDashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping
    public SellerDashboardResponse get(Principal principal) {
        return dashboard.getDashboard(UserManagementService.requireSessionAccount(principal, null));
    }
}
