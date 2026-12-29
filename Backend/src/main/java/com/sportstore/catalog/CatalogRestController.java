package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products")
public class CatalogRestController {

    private static final Set<String> CATEGORIES = Set.of("CLOTHING", "BALL", "EQUIPMENT", "ACCESSORY", "SHOES");
    private final SportProductRepository products;
    private final SportRepository sports;
    private final BrandRepository brands;

    public CatalogRestController(SportProductRepository products, SportRepository sports, BrandRepository brands) {
        this.products = products;
        this.sports = sports;
        this.brands = brands;
    }

    @GetMapping
    public List<SportProduct> getProducts(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String sport,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam MultiValueMap<String, String> parameters) {
        if ((minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Khoảng giá không hợp lệ.");
        }

        String keyword = name == null ? null : name.toLowerCase(Locale.ROOT);
        Set<String> brands = parameters.getOrDefault("brand", List.of()).stream()
                .map(CatalogRestController::normalizeBrand)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet());
        return products.findAll().stream()
                .filter(SportProduct::isActive)
                .filter(product -> keyword == null || product.getName().toLowerCase(Locale.ROOT).contains(keyword))
                .filter(product -> type == null || type.equalsIgnoreCase(product.getType()))
                .filter(product -> sport == null || sport.equalsIgnoreCase(product.getSport()))
                .filter(product -> brands.isEmpty() || brands.contains(normalizeBrand(product.getBrand())))
                .filter(product -> matchesVariant(product, size, minPrice, maxPrice))
                .toList();
    }

    private static boolean matchesVariant(SportProduct product, String size, BigDecimal minPrice, BigDecimal maxPrice) {
        if (size == null && minPrice == null && maxPrice == null) return true;
        if (product.getVariants().isEmpty()) {
            return size == null && matchesPrice(product.getBasePrice(), minPrice, maxPrice);
        }
        return product.getVariants().stream().anyMatch(variant ->
                (size == null || size.equalsIgnoreCase(variant.getSizeLabel()))
                        && matchesPrice(variant.salePrice(), minPrice, maxPrice));
    }

    private static boolean matchesPrice(BigDecimal price, BigDecimal minPrice, BigDecimal maxPrice) {
        if (minPrice == null && maxPrice == null) return true;
        return price != null && (minPrice == null || price.compareTo(minPrice) >= 0)
                && (maxPrice == null || price.compareTo(maxPrice) <= 0);
    }

    private static String normalizeBrand(String brand) {
        return brand == null ? "" : brand.strip().toLowerCase(Locale.ROOT);
    }

    @GetMapping("/best-sellers")
    public List<SportProduct> getBestSellers() {
        return products.findBestSellers();
    }

    @GetMapping("/new-arrivals")
    public List<SportProduct> getNewArrivals() {
        return products.findNewArrivals();
    }

    @GetMapping("/{id}")
    public ResponseEntity<SportProduct> getProduct(@PathVariable String id) {
        return products.findById(id)
                .filter(SportProduct::isActive)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Transactional
    public ResponseEntity<SportProduct> createProduct(@RequestBody SportProduct request) {
        assignClassification(request, request);
        request.setId(null);
        request.setActive(true);
        return ResponseEntity.status(HttpStatus.CREATED).body(saveWithVariants(request));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<SportProduct> updateProduct(@PathVariable String id, @RequestBody SportProduct request) {
        return products.findById(id).map(existing -> {
            existing.setName(request.getName());
            assignClassification(existing, request);
            existing.setBasePrice(request.getBasePrice());
            existing.setImageUrl(request.getImageUrl());
            existing.setDescription(request.getDescription());
            existing.setActive(request.isActive());
            updateVariants(existing, request.getVariants() == null ? List.of() : request.getVariants());
            return ResponseEntity.ok(existing);
        }).orElse(ResponseEntity.notFound().build());
    }

    private void assignClassification(SportProduct product, SportProduct input) {
        String type = input.getType() == null ? "" : input.getType().strip().toUpperCase(Locale.ROOT);
        String sport = input.getSport() == null ? "" : input.getSport().strip();
        String brand = input.getBrand() == null ? "" : input.getBrand().strip();
        if (!CATEGORIES.contains(type) || sport.isEmpty() || sport.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại sản phẩm hoặc môn thể thao không hợp lệ.");
        }
        if (brand.isEmpty() || brand.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thương hiệu không hợp lệ.");
        }
        product.setType(type);
        sports.ensureExists(sport);
        product.assignSport(sports.findByNameIgnoreCase(sport).orElseThrow());
        brands.ensureExists(brand);
        product.setBrand(brand);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Void> catalogConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    private void updateVariants(SportProduct product, List<ProductVariant> requested) {
        Set<ProductVariant> retained = new LinkedHashSet<>();
        for (ProductVariant input : requested) {
            ProductVariant variant = product.getVariants().stream()
                    .filter(current -> Objects.equals(current.getId(), input.getId()))
                    .findFirst()
                    .orElseGet(() -> product.getVariants().stream()
                            .filter(current -> Objects.equals(current.getSku(), input.getSku()))
                            .findFirst().orElseGet(ProductVariant::new));
            if (!retained.add(variant)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Biến thể bị trùng.");
            }
            variant.setProduct(product);
            variant.setSku(input.getSku());
            variant.setSizeLabel(input.getSizeLabel());
            variant.setPriceOverride(input.getPriceOverride());
            if (input.hasInventory()) variant.setStock(input.getStock());
        }
        product.getVariants().retainAll(retained);
        retained.stream().filter(variant -> variant.getId() == null).forEach(product.getVariants()::add);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivateProduct(@PathVariable String id) {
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
