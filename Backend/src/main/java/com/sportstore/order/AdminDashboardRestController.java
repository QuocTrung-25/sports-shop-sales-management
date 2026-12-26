package com.sportstore.order;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardRestController {

    private final AdminDashboardService dashboardService;

    public AdminDashboardRestController(AdminDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public AdminDashboardService.DashboardSummary getSummary() {
        return dashboardService.getSummary();
    }

    @GetMapping("/pending-orders")
    public List<AdminDashboardService.PendingOrder> getPendingOnlineOrders() {
        return dashboardService.getPendingOnlineOrders();
    }
}
