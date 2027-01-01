package com.sportstore.order;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

@Repository
public class AdminDashboardRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public Object[] getLifetimeSummary() {
        Query query = entityManager.createNativeQuery("""
                SELECT
                    COALESCE(SUM(CASE WHEN o.status = 'COMPLETED'
                                           AND (seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL) THEN o.total_amount
                                      WHEN o.status = 'COMPLETED' AND seller.role = 'ROLE_SELLER'
                                           AND o.channel = 'ONLINE' THEN o.total_amount * 0.05
                                      ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN o.status = 'COMPLETED' THEN 1 ELSE 0 END), 0),
                    (SELECT COALESCE(SUM(i.total_cost), 0) FROM inventory_imports i),
                    COALESCE(SUM(CASE WHEN o.status = 'COMPLETED'
                                           AND (seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL) THEN o.total_amount
                                      ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN o.status = 'COMPLETED' AND seller.role = 'ROLE_SELLER'
                                           AND o.channel = 'ONLINE' THEN o.total_amount * 0.05
                                      ELSE 0 END), 0)
                FROM orders o LEFT JOIN users seller ON seller.id = o.seller_id
                """);
        return (Object[]) query.getSingleResult();
    }

    public List<Object[]> getPendingOnlineOrders(int limit) {
        Query query = entityManager.createNativeQuery("""
                SELECT o.id, o.order_code, o.recipient_name, o.total_amount, o.status
                FROM orders o
                WHERE o.channel = 'ONLINE' AND o.status = 'PENDING'
                ORDER BY o.created_at DESC, o.id DESC
                """);
        if (limit > 0) query.setMaxResults(limit);

        List<Object[]> orders = new ArrayList<>();
        for (Object result : query.getResultList()) {
            orders.add((Object[]) result);
        }
        return orders;
    }
}
