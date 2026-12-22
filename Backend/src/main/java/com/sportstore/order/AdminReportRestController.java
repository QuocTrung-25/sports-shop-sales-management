package com.sportstore.order;

import java.math.BigDecimal;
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
        try {
            StringBuilder where = new StringBuilder(" WHERE status IN ('CONFIRMED', 'COMPLETED') ");
            if (from != null) {
                where.append(" AND DATE(created_at) >= :fromDate ");
            }
            if (to != null) {
                where.append(" AND DATE(created_at) <= :toDate ");
            }

            Query summaryQuery = entityManager.createNativeQuery(
                    "SELECT COALESCE(SUM(total_amount), 0), COUNT(*) FROM orders " + where);
            if (from != null) summaryQuery.setParameter("fromDate", from);
            if (to != null) summaryQuery.setParameter("toDate", to);

            Object[] row = (Object[]) summaryQuery.getSingleResult();
            BigDecimal totalRevenue = row[0] != null ? new BigDecimal(row[0].toString()) : BigDecimal.ZERO;
            long orderCount = row[1] instanceof Number n ? n.longValue() : 0L;

            Query dailyQuery = entityManager.createNativeQuery(
                    "SELECT DATE(created_at) AS d, COALESCE(SUM(total_amount), 0), COUNT(*) FROM orders "
                            + where + " GROUP BY DATE(created_at) ORDER BY d ASC");
            if (from != null) dailyQuery.setParameter("fromDate", from);
            if (to != null) dailyQuery.setParameter("toDate", to);

            @SuppressWarnings("unchecked")
            List<Object[]> dailyRows = dailyQuery.getResultList();
            List<Map<String, Object>> breakdown = new ArrayList<>();
            for (Object[] dr : dailyRows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", dr[0] != null ? dr[0].toString() : null);
                item.put("revenue", dr[1] != null ? new BigDecimal(dr[1].toString()) : BigDecimal.ZERO);
                item.put("orders", dr[2] instanceof Number n ? n.longValue() : 0L);
                breakdown.add(item);
            }

            return Map.of(
                    "totalRevenue", totalRevenue,
                    "orderCount", orderCount,
                    "breakdown", breakdown
            );
        } catch (Exception ex) {
            return Map.of(
                    "totalRevenue", BigDecimal.ZERO,
                    "orderCount", 0L,
                    "breakdown", List.of()
            );
        }
    }
}
