package com.sportstore.catalog;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class CatalogRestController {

    private final SportProductRepository products;

    public CatalogRestController(SportProductRepository products) {
        this.products = products;
    }

    @GetMapping
    public List<SportProduct> getProducts(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String sport,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String brand) {
        return products.findAll().stream()
                .filter(product -> product.isActive())
                .filter(product -> name == null || product.getName().toLowerCase().contains(name.toLowerCase()))
                .filter(product -> type == null || product.getType().equalsIgnoreCase(type))
                .filter(product -> sport == null || product.getSport().equalsIgnoreCase(sport))
                .filter(product -> brand == null || product.getBrand().equalsIgnoreCase(brand))
                .filter(product -> size == null || product.getVariants().stream()
                        .anyMatch(variant -> variant.getSizeLabel().equalsIgnoreCase(size)))
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<SportProduct> getProduct(@PathVariable Long id) {
        return products.findById(id)
                .filter(SportProduct::isActive)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<SportProduct> createProduct(@RequestBody SportProduct request) {
        request.setId(null);
        request.setActive(true);
        return ResponseEntity.status(HttpStatus.CREATED).body(saveWithVariants(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SportProduct> updateProduct(@PathVariable Long id, @RequestBody SportProduct request) {
        return products.findById(id).map(existing -> {
            existing.setName(request.getName());
            existing.setType(request.getType());
            existing.setSport(request.getSport());
            existing.setBrand(request.getBrand());
            existing.setBasePrice(request.getBasePrice());
            existing.setImageUrl(request.getImageUrl());
            existing.setDescription(request.getDescription());
            existing.setActive(request.isActive());
            existing.getVariants().clear();
            if (request.getVariants() != null) {
                for (ProductVariant variant : request.getVariants()) {
                    variant.setId(null);
                    variant.setProduct(existing);
                    existing.getVariants().add(variant);
                }
            }
            return ResponseEntity.ok(products.save(existing));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivateProduct(@PathVariable Long id) {
        return products.findById(id).map(product -> {
            product.setActive(false);
            products.save(product);
            return ResponseEntity.noContent().<Void>build();
        }).orElse(ResponseEntity.notFound().build());
    }

    private SportProduct saveWithVariants(SportProduct request) {
        if (request.getVariants() != null) {
            for (ProductVariant variant : request.getVariants()) {
                variant.setId(null);
                variant.setProduct(request);
            }
        }
        return products.save(request);
    }
}
