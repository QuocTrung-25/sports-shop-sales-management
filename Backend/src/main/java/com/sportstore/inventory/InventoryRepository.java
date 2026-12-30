package com.sportstore.inventory;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {
    Optional<Inventory> findByVariant_Id(Long variantId);

    @Query("SELECT i FROM Inventory i JOIN FETCH i.variant v JOIN FETCH v.product "
            + "WHERE i.quantity <= i.minStockThreshold "
            + "AND (v.product.sellerId IS NOT NULL "
            + "OR v.product.id IN (SELECT sp.product.id FROM SupplierProduct sp)) "
            + "ORDER BY i.quantity ASC, v.sku ASC")
    List<Inventory> findLowStock();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.variant.id = :variantId")
    Optional<Inventory> findByVariantIdForUpdate(@Param("variantId") Long variantId);

    void deleteByVariant_Id(Long variantId);
}
