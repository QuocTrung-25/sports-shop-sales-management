package com.sportstore.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryImportItemRepository extends JpaRepository<InventoryImportItem, Long> {
}
