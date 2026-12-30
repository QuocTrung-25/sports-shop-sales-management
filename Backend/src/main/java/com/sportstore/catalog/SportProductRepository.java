package com.sportstore.catalog;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.math.BigDecimal;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SportProductRepository extends JpaRepository<SportProduct, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM SportProduct p WHERE p.id = :id")
    Optional<SportProduct> findByIdForUpdate(@Param("id") Long id);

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

    @Query(value = """
            select p.id from SportProduct p
            where p.active = true
              and (:query is null or lower(p.name) like lower(concat('%', :query, '%'))
                   or lower(p.sportRecord.name) like lower(concat('%', :query, '%'))
                   or exists (select v.id from ProductVariant v where v.product = p
                              and lower(v.sku) like lower(concat('%', :query, '%'))))
              and (:name is null or lower(p.name) like lower(concat('%', :name, '%')))
              and (:sport is null or lower(p.sportRecord.name) = lower(:sport))
              and (:sku is null or exists (select v.id from ProductVariant v
                    where v.product = p and lower(v.sku) like lower(concat('%', :sku, '%'))))
              and ((:size is null and :sku is null and :minPrice is null and :maxPrice is null)
                   or exists (select v.id from ProductVariant v where v.product = p
                       and (:size is null or lower(v.sizeLabel) = lower(:size))
                       and (:sku is null or lower(v.sku) like lower(concat('%', :sku, '%')))
                       and (:minPrice is null or coalesce(v.priceOverride, p.basePrice) >= :minPrice)
                       and (:maxPrice is null or coalesce(v.priceOverride, p.basePrice) <= :maxPrice)))
            """,
            countQuery = """
                    select count(p.id) from SportProduct p
                    where p.active = true
                      and (:query is null or lower(p.name) like lower(concat('%', :query, '%'))
                           or lower(p.sportRecord.name) like lower(concat('%', :query, '%'))
                           or exists (select v.id from ProductVariant v where v.product = p
                                      and lower(v.sku) like lower(concat('%', :query, '%'))))
                      and (:name is null or lower(p.name) like lower(concat('%', :name, '%')))
                      and (:sport is null or lower(p.sportRecord.name) = lower(:sport))
                      and (:sku is null or exists (select v.id from ProductVariant v
                            where v.product = p and lower(v.sku) like lower(concat('%', :sku, '%'))))
                      and ((:size is null and :sku is null and :minPrice is null and :maxPrice is null)
                           or exists (select v.id from ProductVariant v where v.product = p
                               and (:size is null or lower(v.sizeLabel) = lower(:size))
                               and (:sku is null or lower(v.sku) like lower(concat('%', :sku, '%')))
                               and (:minPrice is null or coalesce(v.priceOverride, p.basePrice) >= :minPrice)
                               and (:maxPrice is null or coalesce(v.priceOverride, p.basePrice) <= :maxPrice)))
                    """)
    Page<Long> searchSellerProductIds(@Param("query") String query,
                                      @Param("name") String name,
                                      @Param("sport") String sport,
                                      @Param("sku") String sku,
                                      @Param("size") String size,
                                      @Param("minPrice") BigDecimal minPrice,
                                      @Param("maxPrice") BigDecimal maxPrice,
                                      Pageable pageable);

    List<SportProduct> findAllByIdIn(Collection<Long> ids);
}
