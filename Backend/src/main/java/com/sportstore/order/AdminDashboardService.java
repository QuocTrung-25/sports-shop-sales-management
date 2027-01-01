package com.sportstore.order;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDashboardService {

    private final AdminDashboardRepository dashboardRepository;

    public AdminDashboardService(AdminDashboardRepository dashboardRepository) {
        this.dashboardRepository = dashboardRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummary getSummary() {
        Object[] values = dashboardRepository.getLifetimeSummary();
        BigDecimal revenue = decimal(values[0]);
        BigDecimal importCost = decimal(values[2]);
        BigDecimal adminSales = decimal(values[3]);
        BigDecimal sellerCommission = decimal(values[4]);
        return new DashboardSummary(
                revenue,
                number(values[1]),
                importCost,
                revenue.subtract(importCost),
                adminSales,
                sellerCommission,
                orders(dashboardRepository.getPendingOnlineOrders(5)));
    }

    @Transactional(readOnly = true)
    public List<PendingOrder> getPendingOnlineOrders() {
        return orders(dashboardRepository.getPendingOnlineOrders(0));
    }

    private List<PendingOrder> orders(List<Object[]> rows) {
        return rows.stream()
                .map(row -> new PendingOrder(
                        number(row[0]),
                        row[1] != null ? row[1].toString() : "",
                        row[2] != null ? row[2].toString() : "",
                        decimal(row[3]),
                        row[4] != null ? row[4].toString() : "PENDING"))
                .toList();
    }

    private BigDecimal decimal(Object value) {
        return value != null ? new BigDecimal(value.toString()) : BigDecimal.ZERO;
    }

    private long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    public record DashboardSummary(
            BigDecimal totalRevenue,
            long completedOrders,
            BigDecimal totalImportCost,
            BigDecimal estimatedProfit,
            BigDecimal adminSales,
            BigDecimal sellerCommission,
            List<PendingOrder> pendingOrders) {}

    public record PendingOrder(
            long id,
            String orderCode,
            String customerName,
            BigDecimal totalAmount,
            String status) {}
}
