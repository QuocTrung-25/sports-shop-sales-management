package com.sportstore.catalog;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seller/products")
public class SellerProductRestController {

    private final CatalogService catalog;

    public SellerProductRestController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<SportProductResponse> list(@RequestParam(required = false) String channel,
                                           Authentication authentication) {
        return catalog.sellerProducts(authentication.getName(), channel);
    }

    @PostMapping
    public ResponseEntity<SportProductResponse> create(@RequestBody SportProduct request,
                                                        Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                SportProductResponse.from(catalog.createSellerProduct(request, authentication.getName())));
    }

    @PutMapping("/{id}")
    public SportProductResponse update(@PathVariable Long id, @RequestBody SportProduct request,
                                       Authentication authentication) {
        return SportProductResponse.from(catalog.updateSellerProduct(id, request, authentication.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id, Authentication authentication) {
        catalog.deactivateSellerProduct(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
