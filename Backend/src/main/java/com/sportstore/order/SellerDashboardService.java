package com.sportstore.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SellerDashboardService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final OrderRepository orders;
    private final OrderService orderService;

    public SellerDashboardService(OrderRepository orders, OrderService orderService) {
        this.orders = orders;
        this.orderService = orderService;
    }

    @Transactional(readOnly = true)
    public SellerDashboardResponse getDashboard(Long sellerId) {
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.minusDays(6);
        Map<LocalDate, MutableDailySales> daily = new HashMap<>();
        for (int offset = 0; offset < 7; offset++) {
            daily.put(firstDay.plusDays(offset), new MutableDailySales());
        }
        for (OrderRepository.DailySellerSales row : orders.findDailySellerSales(sellerId, firstDay.atStartOfDay())) {
            MutableDailySales value = daily.get(row.getSaleDate());
            if (value == null) continue;
            if (OrderChannel.POS.name().equals(row.getChannel())) {
                value.posOrderCount = row.getOrderCount();
                value.posRevenue = row.getRevenue();
            } else if (OrderChannel.ONLINE.name().equals(row.getChannel())) {
                value.onlineOrderCount = row.getOrderCount();
                value.onlineRevenue = row.getRevenue();
            }
        }

        List<SellerDashboardResponse.DailySales> trend = new ArrayList<>(7);
        for (LocalDate date = firstDay; !date.isAfter(today); date = date.plusDays(1)) {
            MutableDailySales value = daily.get(date);
            trend.add(new SellerDashboardResponse.DailySales(date, value.posOrderCount, value.onlineOrderCount,
                    value.posRevenue, value.onlineRevenue));
        }

        var pending = orderService.searchSellerOrders(sellerId, OrderChannel.ONLINE.name(), OrderStatus.PENDING.name(),
                null, null, null, null,
                PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return new SellerDashboardResponse(
                orders.countBySellerId(sellerId),
                orders.countPendingForSeller(sellerId, OrderStatus.PENDING, OrderChannel.ONLINE),
                orders.countBySellerIdAndStatus(sellerId, OrderStatus.CONFIRMED),
                orders.countBySellerIdAndStatus(sellerId, OrderStatus.COMPLETED),
                revenue(sellerId, OrderChannel.POS),
                revenue(sellerId, OrderChannel.ONLINE),
                trend,
                pending);
    }

    private BigDecimal revenue(Long sellerId, OrderChannel channel) {
        BigDecimal value = orders.sumCompletedSales(sellerId, channel, OrderStatus.COMPLETED);
        return value == null ? ZERO : value;
    }

    private static final class MutableDailySales {
        private long posOrderCount;
        private long onlineOrderCount;
        private BigDecimal posRevenue = ZERO;
        private BigDecimal onlineRevenue = ZERO;
    }
}
