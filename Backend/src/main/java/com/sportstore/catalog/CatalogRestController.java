package com.sportstore.catalog;

import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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

    private final CatalogService catalogService;

    public CatalogRestController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<SportProductResponse> getProducts(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String sport,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) List<String> brand,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false, defaultValue = "false") boolean includeInactive,
            Authentication authentication) {
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return catalogService.searchProducts(name, type, sport, brand, size, includeInactive && isAdmin,
                        sort, period, from, to, minPrice, maxPrice)
                .stream()
                .map(SportProductResponse::from)
                .toList();
    }

    @GetMapping("/best-sellers")
    public List<SportProductResponse> getBestSellers() {
        return catalogService.homeProducts(true);
    }

    @GetMapping("/new-arrivals")
    public List<SportProductResponse> getNewArrivals() {
        return catalogService.homeProducts(false);
    }

    @GetMapping("/{id}")
    public ResponseEntity<SportProductResponse> getProduct(@PathVariable Long id) {
        return ResponseEntity.ok(SportProductResponse.from(catalogService.getActiveProduct(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SportProductResponse> createProduct(@RequestBody SportProduct request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SportProductResponse.from(catalogService.createProduct(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SportProductResponse> updateProduct(@PathVariable Long id, @RequestBody SportProduct request) {
        return ResponseEntity.ok(SportProductResponse.from(catalogService.updateProduct(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivateProduct(@PathVariable Long id) {
        catalogService.deactivateProduct(id);
        return ResponseEntity.noContent().build();
    }
}
