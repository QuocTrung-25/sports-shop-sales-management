package com.sportstore.catalog;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

@Repository
public class ProductSalesRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public Map<Long, Long> getCompletedSalesByProduct(LocalDate from, LocalDate to) {
        StringBuilder where = new StringBuilder("WHERE o.status = 'COMPLETED' ");
        if (from != null) where.append("AND DATE(o.created_at) >= :fromDate ");
        if (to != null) where.append("AND DATE(o.created_at) <= :toDate ");
        Query query = entityManager.createNativeQuery(
                "SELECT v.product_id, COALESCE(SUM(oi.quantity), 0) "
                        + "FROM order_items oi "
                        + "JOIN orders o ON o.id = oi.order_id "
                        + "JOIN product_variants v ON v.id = oi.variant_id "
                        + where
                        + "GROUP BY v.product_id ORDER BY SUM(oi.quantity) DESC");
        if (from != null) query.setParameter("fromDate", from);
        if (to != null) query.setParameter("toDate", to);

        Map<Long, Long> quantities = new HashMap<>();
        for (Object result : query.getResultList()) {
            Object[] row = (Object[]) result;
            quantities.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return quantities;
    }
}
