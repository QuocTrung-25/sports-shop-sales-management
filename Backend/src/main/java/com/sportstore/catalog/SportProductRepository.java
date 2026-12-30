package com.sportstore.catalog;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SportProductRepository extends JpaRepository<SportProduct, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM SportProduct p WHERE p.id = :id")
    Optional<SportProduct> findByIdForUpdate(@Param("id") Long id);

    List<SportProduct> findBySellerIdOrderByIdDesc(Long sellerId);
    List<SportProduct> findAllByActiveTrueOrderByNameAsc();

    @Query("""
            SELECT p FROM SportProduct p
            WHERE p.sellerId IS NOT NULL
               OR p.id IN (SELECT sp.product.id FROM SupplierProduct sp)
            """)
    List<SportProduct> findAllWithOwner();

    @Query("""
            SELECT p FROM SportProduct p
            WHERE p.id = :id
              AND (p.sellerId IS NOT NULL
                   OR p.id IN (SELECT sp.product.id FROM SupplierProduct sp))
            """)
    Optional<SportProduct> findByIdWithOwner(@Param("id") Long id);

    @Query("""
            SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
            FROM SportProduct p
            WHERE p.id = :id
              AND (p.sellerId IS NOT NULL
                   OR p.id IN (SELECT sp.product.id FROM SupplierProduct sp))
            """)
    boolean hasOwner(@Param("id") Long id);

    @Query(value = """
            SELECT p.* FROM products p
            WHERE p.is_active = TRUE
              AND p.sales_channel IN ('ONLINE', 'BOTH')
              AND (p.seller_id IS NOT NULL
                   OR EXISTS (SELECT 1 FROM supplier_products sp WHERE sp.product_id = p.id))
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
              AND p.sales_channel IN ('ONLINE', 'BOTH')
              AND (p.seller_id IS NOT NULL
                   OR EXISTS (SELECT 1 FROM supplier_products sp WHERE sp.product_id = p.id))
            ORDER BY sales.units_sold DESC, p.id
            LIMIT 4
            """, nativeQuery = true)
    List<SportProduct> findBestSellers();
}
