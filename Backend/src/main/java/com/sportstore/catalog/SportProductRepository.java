package com.sportstore.catalog;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SportProductRepository extends JpaRepository<SportProduct, Long> {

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
                                      @Param("minPrice") java.math.BigDecimal minPrice,
                                      @Param("maxPrice") java.math.BigDecimal maxPrice,
                                      Pageable pageable);

    List<SportProduct> findAllByIdIn(java.util.Collection<Long> ids);
}
