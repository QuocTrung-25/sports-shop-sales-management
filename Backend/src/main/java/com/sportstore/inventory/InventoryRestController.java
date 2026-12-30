package com.sportstore.inventory;

import java.util.List;

import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/inventory")
public class InventoryRestController {

    private final InventoryService inventoryService;

    public InventoryRestController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public List<ProductVariantResponse> getInventory() {
        return inventoryService.getAllInventory().stream().map(ProductVariantResponse::from).toList();
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<ProductVariantResponse>> getProductInventory(@PathVariable Long productId) {
        return ResponseEntity.ok(inventoryService.getProductInventory(productId).stream()
                .map(ProductVariantResponse::from)
                .toList());
    }

    @GetMapping("/{variantId}")
    public ResponseEntity<ProductVariantResponse> getVariantInventory(@PathVariable Long variantId) {
        return ResponseEntity.ok(ProductVariantResponse.from(inventoryService.getVariantInventory(variantId)));
    }

    @PutMapping("/{variantId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductVariantResponse> updateStock(@PathVariable Long variantId,
                                                               @RequestParam int stock) {
        return ResponseEntity.ok(ProductVariantResponse.from(
                inventoryService.setAbsoluteStock(variantId, stock, "ADMIN_MANUAL_UPDATE")));
    }
}
