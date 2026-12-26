package com.sportstore.inventory;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InventoryImportRepository extends JpaRepository<InventoryImport, Long> {
    List<InventoryImport> findAllByOrderByCreatedAtDesc();
    Optional<InventoryImport> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            SELECT DISTINCT TRIM(i.supplierName)
            FROM InventoryImport i
            WHERE i.supplierName IS NOT NULL AND TRIM(i.supplierName) <> ''
            ORDER BY TRIM(i.supplierName)
            """)
    List<String> findDistinctSupplierNames();
}
