package com.sportstore.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SportProductRepository extends JpaRepository<SportProduct, String> {

    @Query(value = """
            SELECT p.* FROM products p
            WHERE p.is_active = TRUE
            ORDER BY p.created_at DESC, p.id DESC
            LIMIT 4
            """, nativeQuery = true)
    List<SportProduct> findNewArrivals();

    @Query(value = """
            SELECT p.* FROM products p
            JOIN (
                SELECT v.product_id, SUM(i.quantity) AS units_sold
                FROM orders o
                JOIN order_items i ON i.order_id = o.id
                JOIN product_variants v ON v.id = i.variant_id
                WHERE o.status = 'COMPLETED'
                GROUP BY v.product_id
            ) sales ON sales.product_id = p.id
            WHERE p.is_active = TRUE
            ORDER BY sales.units_sold DESC, p.id
            LIMIT 4
            """, nativeQuery = true)
    List<SportProduct> findBestSellers();
}
