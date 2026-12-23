package com.sportstore.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportRestController {

    @PersistenceContext
    private EntityManager entityManager;

    @GetMapping("/revenue")
    public Map<String, Object> getRevenueReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        StringBuilder where = new StringBuilder(" WHERE o.status IN ('CONFIRMED', 'COMPLETED') ");
        if (from != null) where.append(" AND DATE(o.created_at) >= :fromDate ");
        if (to != null) where.append(" AND DATE(o.created_at) <= :toDate ");

        Query summaryQuery = entityManager.createNativeQuery(
                "SELECT COALESCE(SUM(o.total_amount), 0), COUNT(*) FROM orders o " + where);
        bindDates(summaryQuery, from, to);
        Object[] summary = (Object[]) summaryQuery.getSingleResult();
        BigDecimal totalRevenue = toBigDecimal(summary[0]);
        long orderCount = summary[1] instanceof Number number ? number.longValue() : 0L;
        BigDecimal avgOrderValue = orderCount > 0
                ? totalRevenue.divide(BigDecimal.valueOf(orderCount), 0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Query dailyQuery = entityManager.createNativeQuery(
                "SELECT DATE(o.created_at), COALESCE(SUM(o.total_amount), 0), COUNT(*) FROM orders o "
                        + where + " GROUP BY DATE(o.created_at) ORDER BY DATE(o.created_at)");
        bindDates(dailyQuery, from, to);
        @SuppressWarnings("unchecked")
        List<Object[]> dailyRows = dailyQuery.getResultList();
        List<Map<String, Object>> breakdown = new ArrayList<>();
        for (Object[] row : dailyRows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", row[0] != null ? row[0].toString() : null);
            item.put("revenue", toBigDecimal(row[1]));
            item.put("orders", row[2] instanceof Number number ? number.longValue() : 0L);
            breakdown.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalRevenue", totalRevenue);
        result.put("orderCount", orderCount);
        result.put("avgOrderValue", avgOrderValue);
        result.put("breakdown", breakdown);
        result.put("revenueByCategory", queryRevenueByCategory(where, from, to, totalRevenue));
        result.put("topProducts", queryTopProducts(where, from, to));
        result.put("recentOrders", queryRecentOrders());
        return result;
    }

    private List<Map<String, Object>> queryRevenueByCategory(
            StringBuilder where, LocalDate from, LocalDate to, BigDecimal totalRevenue) {
        Query query = entityManager.createNativeQuery(
                "SELECT p.category, COALESCE(SUM(oi.quantity * oi.unit_price), 0) "
                        + "FROM order_items oi "
                        + "JOIN orders o ON o.id = oi.order_id "
                        + "JOIN product_variants pv ON pv.id = oi.variant_id "
                        + "JOIN products p ON p.id = pv.product_id "
                        + where + " GROUP BY p.category ORDER BY SUM(oi.quantity * oi.unit_price) DESC");
        bindDates(query, from, to);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            BigDecimal revenue = toBigDecimal(row[1]);
            int percentage = totalRevenue.signum() > 0
                    ? revenue.multiply(BigDecimal.valueOf(100))
                            .divide(totalRevenue, 0, RoundingMode.HALF_UP).intValue()
                    : 0;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("category", row[0] != null ? row[0].toString() : "Khác");
            item.put("revenue", revenue);
            item.put("percentage", percentage);
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> queryTopProducts(StringBuilder where, LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery(
                "SELECT p.id, p.name, p.category, p.base_price, COALESCE(SUM(oi.quantity), 0), "
                        + "COALESCE(SUM(oi.quantity * oi.unit_price), 0) "
                        + "FROM order_items oi "
                        + "JOIN orders o ON o.id = oi.order_id "
                        + "JOIN product_variants pv ON pv.id = oi.variant_id "
                        + "JOIN products p ON p.id = pv.product_id "
                        + where + " GROUP BY p.id, p.name, p.category, p.base_price "
                        + "ORDER BY SUM(oi.quantity) DESC LIMIT 5");
        bindDates(query, from, to);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("productId", row[0] != null ? ((Number) row[0]).longValue() : null);
            item.put("name", row[1] != null ? row[1].toString() : "");
            item.put("category", row[2] != null ? row[2].toString() : "");
            item.put("basePrice", toBigDecimal(row[3]));
            item.put("quantitySold", row[4] instanceof Number number ? number.longValue() : 0L);
            item.put("revenue", toBigDecimal(row[5]));
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> queryRecentOrders() {
        Query query = entityManager.createNativeQuery(
                "SELECT id, channel, status, total_amount, created_at FROM orders ORDER BY created_at DESC LIMIT 5");
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0] != null ? ((Number) row[0]).longValue() : null);
            item.put("channel", "POS".equals(row[1]) ? "Tại quầy" : "Trực tuyến");
            item.put("status", row[2] != null ? row[2].toString() : "PENDING");
            item.put("totalAmount", toBigDecimal(row[3]));
            item.put("createdAt", row[4] != null ? row[4].toString() : null);
            result.add(item);
        }
        return result;
    }

    private void bindDates(Query query, LocalDate from, LocalDate to) {
        if (from != null) query.setParameter("fromDate", from);
        if (to != null) query.setParameter("toDate", to);
    }

    private BigDecimal toBigDecimal(Object value) {
        return value != null ? new BigDecimal(value.toString()) : BigDecimal.ZERO;
    }
}
