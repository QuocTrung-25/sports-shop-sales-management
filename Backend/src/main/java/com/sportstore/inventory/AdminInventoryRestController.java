package com.sportstore.inventory;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/inventory")
public class AdminInventoryRestController {

    private final InventoryService inventoryService;

    public AdminInventoryRestController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasRole('ADMIN')")
    public List<LowStockItem> getLowStock() {
        return inventoryService.getLowStock().stream()
                .map(item -> new LowStockItem(
                        item.getVariantId(),
                        item.getVariant().getSku(),
                        item.getVariant().getProductName(),
                        item.getVariant().getSizeLabel(),
                        item.getQuantity(),
                        item.getMinStockThreshold()))
                .toList();
    }

    public record LowStockItem(
            Long variantId,
            String sku,
            String productName,
            String sizeLabel,
            int quantity,
            int minStockThreshold) {}
}
