package com.sportstore.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, String> {
    Optional<ProductVariant> findBySku(String sku);

    @Query("""
            select variant.id as variantId, product.imageUrl as imageUrl
            from ProductVariant variant join variant.product product
            where variant.id in :ids and product.imageUrl is not null
            """)
    List<VariantImage> findImagesByVariantId(@Param("ids") Collection<String> variantIds);

    interface VariantImage {
        String getVariantId();
        String getImageUrl();
    }
}
