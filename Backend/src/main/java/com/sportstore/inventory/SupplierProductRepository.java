package com.sportstore.inventory;

import java.util.List;

import com.sportstore.catalog.SportProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierProductRepository extends JpaRepository<SupplierProduct, Long> {
    boolean existsBySupplier_IdAndProduct_Id(Long supplierId, Long productId);

    @Query("""
            SELECT sp.product
            FROM SupplierProduct sp
            WHERE sp.supplier.id = :supplierId AND sp.product.active = true
            ORDER BY sp.product.name, sp.product.id
            """)
    List<SportProduct> findActiveProductsBySupplierId(@Param("supplierId") Long supplierId);
}
