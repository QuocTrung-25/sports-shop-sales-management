package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.Set;

import com.sportstore.common.PageRequestFactory;
import com.sportstore.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seller/products")
@PreAuthorize("hasAnyRole('SELLER', 'ADMIN')")
public class SellerProductRestController {

    private final CatalogService catalog;

    public SellerProductRestController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public PageResponse<SportProductResponse> search(@RequestParam(required = false) String q,
                                                     @RequestParam(required = false) String name,
                                                     @RequestParam(required = false) String sport,
                                                     @RequestParam(required = false) String sku,
                                                     @RequestParam(required = false) String productSize,
                                                     @RequestParam(required = false) BigDecimal minPrice,
                                                     @RequestParam(required = false) BigDecimal maxPrice,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "10") int size,
                                                     @RequestParam(defaultValue = "name") String sortBy,
                                                     @RequestParam(defaultValue = "asc") String direction) {
        Pageable pageable = PageRequestFactory.create(page, size, sortBy, direction,
                "name", Set.of("id", "name", "basePrice"));
        return catalog.searchSellerCatalog(q, name, sport, sku, productSize, minPrice, maxPrice, pageable);
    }
}
