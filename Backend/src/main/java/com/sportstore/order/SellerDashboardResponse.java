package com.sportstore.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.sportstore.common.PageResponse;

public record SellerDashboardResponse(long handledOrders,
                                      long pendingOrders,
                                      long confirmedOrders,
                                      long completedOrders,
                                      BigDecimal posRevenue,
                                      BigDecimal onlineRevenue,
                                      List<DailySales> revenueTrend,
                                      PageResponse<OrderResponse> recentPendingOrders) {

    public record DailySales(LocalDate date,
                             long posOrderCount,
                             long onlineOrderCount,
                             BigDecimal posRevenue,
                             BigDecimal onlineRevenue) {
    }
}
