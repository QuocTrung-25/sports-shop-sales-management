package com.sportstore.inventory;

import java.util.List;

import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportProductRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryRestController {

    private final ProductVariantRepository variants;
    private final SportProductRepository products;

    public InventoryRestController(ProductVariantRepository variants, SportProductRepository products) {
        this.variants = variants;
        this.products = products;
    }

    @GetMapping
    public List<ProductVariant> getInventory() {
        return variants.findAll();
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<ProductVariant>> getProductInventory(@PathVariable String productId) {
        return products.findById(productId)
                .map(product -> ResponseEntity.ok(product.getVariants()))
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{variantId}")
    public ResponseEntity<ProductVariant> updateStock(@PathVariable String variantId,
                                                       @RequestParam int stock) {
        if (stock < 0) return ResponseEntity.badRequest().build();
        return variants.findById(variantId).map(variant -> {
            variant.setStock(stock);
            return ResponseEntity.ok(variants.save(variant));
        }).orElse(ResponseEntity.notFound().build());
    }
}
