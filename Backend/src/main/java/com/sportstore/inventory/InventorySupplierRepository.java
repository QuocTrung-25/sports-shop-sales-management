package com.sportstore.inventory;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InventorySupplierRepository extends JpaRepository<InventorySupplier, Long> {
    List<InventorySupplier> findAllByOrderByNameAsc();
    Optional<InventorySupplier> findByNameIgnoreCase(String name);
}
