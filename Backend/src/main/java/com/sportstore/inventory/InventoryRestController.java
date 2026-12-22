package com.sportstore.inventory;

import java.util.List;

import com.sportstore.catalog.ProductVariant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryRestController {

    private final InventoryService inventoryService;

    public InventoryRestController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public List<ProductVariant> getInventory() {
        return inventoryService.getAllInventory();
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<ProductVariant>> getProductInventory(@PathVariable Long productId) {
        return ResponseEntity.ok(inventoryService.getProductInventory(productId));
    }

    @GetMapping("/{variantId}")
    public ResponseEntity<ProductVariant> getVariantInventory(@PathVariable Long variantId) {
        return ResponseEntity.ok(inventoryService.getVariantInventory(variantId));
    }

    @PutMapping("/{variantId}")
    public ResponseEntity<ProductVariant> updateStock(@PathVariable Long variantId,
                                                      @RequestParam int stock) {
        return ResponseEntity.ok(inventoryService.setAbsoluteStock(variantId, stock, "ADMIN_MANUAL_UPDATE"));
    }
}
