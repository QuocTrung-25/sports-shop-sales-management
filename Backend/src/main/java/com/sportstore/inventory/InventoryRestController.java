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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

@RestController
@RequestMapping("/api/inventory")
public class InventoryRestController {

    private final InventoryService inventoryService;

    public InventoryRestController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductVariantResponse> getInventory() {
        return inventoryService.getAllInventory().stream().map(ProductVariantResponse::from).toList();
    }

    @GetMapping("/product/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ProductVariantResponse>> getProductInventory(@PathVariable Long productId) {
        return ResponseEntity.ok(inventoryService.getProductInventory(productId).stream()
                .map(ProductVariantResponse::from)
                .toList());
    }

    @GetMapping("/{variantId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductVariantResponse> getVariantInventory(@PathVariable Long variantId) {
        return ResponseEntity.ok(ProductVariantResponse.from(inventoryService.getVariantInventory(variantId)));
    }

    @PutMapping("/{variantId}")
    @PreAuthorize("hasAnyRole('ADMIN','SELLER')")
    public ResponseEntity<ProductVariantResponse> updateStock(@PathVariable Long variantId,
                                                               @RequestParam int stock,
                                                               Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
        var updated = admin
                ? inventoryService.setAbsoluteStock(variantId, stock, "ADMIN_MANUAL_UPDATE")
                : inventoryService.setSellerStock(variantId, stock, authentication.getName());
        return ResponseEntity.ok(ProductVariantResponse.from(updated));
    }
}
