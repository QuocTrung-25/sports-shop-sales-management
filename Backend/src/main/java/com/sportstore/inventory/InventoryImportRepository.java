package com.sportstore.inventory;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryImportRepository extends JpaRepository<InventoryImport, Long> {
    List<InventoryImport> findAllByOrderByCreatedAtDesc();
    Optional<InventoryImport> findByIdempotencyKey(String idempotencyKey);
}
