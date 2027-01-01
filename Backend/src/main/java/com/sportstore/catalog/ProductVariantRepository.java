package com.sportstore.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {
    Optional<ProductVariant> findBySku(String sku);
    Optional<ProductVariant> findBySkuIgnoreCase(String sku);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM ProductVariant v WHERE v.id = :id")
    Optional<ProductVariant> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT v FROM ProductVariant v JOIN FETCH v.product p
            WHERE p.sellerId IS NOT NULL
               OR p.id IN (SELECT sp.product.id FROM SupplierProduct sp)
            """)
    List<ProductVariant> findAllWithOwnedProduct();

    @Query("""
            select variant.id as variantId, product.imageUrl as imageUrl
            from ProductVariant variant join variant.product product
            where variant.id in :ids and product.imageUrl is not null
            """)
    List<VariantImage> findImagesByVariantId(@Param("ids") Collection<Long> variantIds);

    interface VariantImage {
        Long getVariantId();
        String getImageUrl();
    }

    @Query("""
            select variant.id as variantId, variant.sku as sku
            from ProductVariant variant
            where variant.id in :ids
            """)
    List<VariantSku> findSkusByVariantIdIn(@Param("ids") Collection<Long> variantIds);

    interface VariantSku {
        Long getVariantId();
        String getSku();
    }
}
