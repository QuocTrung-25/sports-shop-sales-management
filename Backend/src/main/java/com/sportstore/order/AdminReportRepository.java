package com.sportstore.order;

import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

@Repository
public class AdminReportRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public Object[] getSummary(LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery(
                "SELECT COALESCE(SUM(CASE WHEN seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL THEN o.total_amount "
                                + "WHEN seller.role = 'ROLE_SELLER' AND o.channel = 'ONLINE' THEN o.total_amount * 0.05 ELSE 0 END), 0), COUNT(*), "
                                + "COALESCE(SUM(CASE WHEN o.channel = 'ONLINE' AND (seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL) THEN o.total_amount "
                                + "WHEN o.channel = 'ONLINE' AND seller.role = 'ROLE_SELLER' THEN o.total_amount * 0.05 ELSE 0 END), 0), "
                                + "COALESCE(SUM(CASE WHEN o.channel = 'POS' AND (seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL) THEN o.total_amount ELSE 0 END), 0), "
                                        + "COALESCE(SUM(o.total_amount), 0), "
                                        + "COALESCE(SUM(CASE WHEN seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL THEN o.total_amount ELSE 0 END), 0), "
                                        + "COALESCE(SUM(CASE WHEN seller.role = 'ROLE_SELLER' AND o.channel = 'ONLINE' THEN o.total_amount * 0.05 ELSE 0 END), 0) "
                                + "FROM orders o LEFT JOIN users seller ON seller.id = o.seller_id " + dateFilter(from, to));
        bindDates(query, from, to);
        return (Object[]) query.getSingleResult();
    }

    public List<Object[]> getDailyRevenue(LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery(
                "SELECT DATE(o.created_at), "
                        + "COALESCE(SUM(CASE WHEN seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL THEN o.total_amount "
                        + "WHEN seller.role = 'ROLE_SELLER' AND o.channel = 'ONLINE' THEN o.total_amount * 0.05 ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN o.channel = 'ONLINE' AND (seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL) THEN o.total_amount "
                        + "WHEN o.channel = 'ONLINE' AND seller.role = 'ROLE_SELLER' THEN o.total_amount * 0.05 ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN o.channel = 'POS' AND (seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL) THEN o.total_amount ELSE 0 END), 0), COUNT(*), "
                        + "COALESCE(SUM(CASE WHEN seller.role = 'ROLE_ADMIN' OR o.seller_id IS NULL THEN o.total_amount ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN seller.role = 'ROLE_SELLER' AND o.channel = 'ONLINE' THEN o.total_amount * 0.05 ELSE 0 END), 0) "
                        + "FROM orders o LEFT JOIN users seller ON seller.id = o.seller_id " + dateFilter(from, to)
                        + " GROUP BY DATE(o.created_at) ORDER BY DATE(o.created_at)");
        bindDates(query, from, to);
        return query.getResultList();
    }

    public List<Object[]> getTopProducts(LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery(
                "SELECT oi.variant_id, oi.product_name_snapshot, COALESCE(SUM(oi.quantity), 0), "
                        + "COALESCE(SUM(oi.line_total), 0) "
                        + "FROM order_items oi JOIN orders o ON o.id = oi.order_id "
                        + dateFilter(from, to)
                        + " GROUP BY oi.variant_id, oi.product_name_snapshot "
                        + "ORDER BY SUM(oi.quantity) DESC, SUM(oi.line_total) DESC LIMIT 5");
        bindDates(query, from, to);
        return query.getResultList();
    }

    public Object[] getPurchaseSummary(LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery(
                "SELECT COALESCE(SUM(i.total_cost), 0), COUNT(*) "
                        + "FROM inventory_imports i " + importDateFilter(from, to));
        bindImportDates(query, from, to);
        return (Object[]) query.getSingleResult();
    }

    public List<Object[]> getDailyPurchaseCost(LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery(
                "SELECT DATE(i.created_at), COALESCE(SUM(i.total_cost), 0) "
                        + "FROM inventory_imports i " + importDateFilter(from, to)
                        + " GROUP BY DATE(i.created_at) ORDER BY DATE(i.created_at)");
        bindImportDates(query, from, to);
        return query.getResultList();
    }

    private String dateFilter(LocalDate from, LocalDate to) {
        StringBuilder where = new StringBuilder("WHERE o.status = 'COMPLETED' ");
        if (from != null) where.append("AND DATE(o.created_at) >= :fromDate ");
        if (to != null) where.append("AND DATE(o.created_at) <= :toDate ");
        return where.toString();
    }

    private void bindDates(Query query, LocalDate from, LocalDate to) {
        if (from != null) query.setParameter("fromDate", from);
        if (to != null) query.setParameter("toDate", to);
    }

    private String importDateFilter(LocalDate from, LocalDate to) {
        StringBuilder where = new StringBuilder("WHERE 1 = 1 ");
        if (from != null) where.append("AND DATE(i.created_at) >= :fromDate ");
        if (to != null) where.append("AND DATE(i.created_at) <= :toDate ");
        return where.toString();
    }

    private void bindImportDates(Query query, LocalDate from, LocalDate to) {
        if (from != null) query.setParameter("fromDate", from);
        if (to != null) query.setParameter("toDate", to);
    }
}
