package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.sportstore.config.ApiException;
import com.sportstore.common.PageResponse;
import com.sportstore.inventory.Inventory;
import com.sportstore.inventory.InventoryRepository;
import com.sportstore.inventory.InventoryService;
import com.sportstore.reporting.ReportingPeriodResolver;
import com.sportstore.reporting.ReportingPeriodResolver.DateRange;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private static final Set<String> CATEGORIES = Set.of("CLOTHING", "BALL", "EQUIPMENT", "ACCESSORY", "SHOES");

    private final SportProductRepository products;
    private final ProductVariantRepository variants;
    private final SportRepository sports;
    private final BrandRepository brands;
    private final InventoryRepository inventory;
    private final SalespointCatalogAdapter salespointCatalog;
    private final InventoryService inventoryService;
    private final SalespointCatalogSyncService salespointCatalogSync;
    private final ProductSalesRepository productSales;
    private final ReportingPeriodResolver periodResolver;

    @PersistenceContext
    private EntityManager entityManager;

    public CatalogService(SportProductRepository products,
                          ProductVariantRepository variants,
                          SportRepository sports,
                          BrandRepository brands,
                          InventoryRepository inventory,
                          SalespointCatalogAdapter salespointCatalog,
                          InventoryService inventoryService,
                          SalespointCatalogSyncService salespointCatalogSync,
                          ProductSalesRepository productSales,
                          ReportingPeriodResolver periodResolver) {
        this.products = products;
        this.variants = variants;
        this.sports = sports;
        this.brands = brands;
        this.inventory = inventory;
        this.salespointCatalog = salespointCatalog;
        this.inventoryService = inventoryService;
        this.salespointCatalogSync = salespointCatalogSync;
        this.productSales = productSales;
        this.periodResolver = periodResolver;
    }

    @Transactional(readOnly = true)
    public List<SportProduct> searchActiveProducts(String name, String type, String sport, String brand, String size) {
        return searchProducts(name, type, sport, brand, size, false);
    }

    @Transactional(readOnly = true)
    public List<SportProduct> searchProducts(String name, String type, String sport, String brand, String size, boolean includeInactive) {
        return searchProducts(name, type, sport, brand == null ? List.of() : List.of(brand), size,
                includeInactive, null, null, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<SportProduct> searchProducts(
            String name,
            String type,
            String sport,
            List<String> brands,
            String size,
            boolean includeInactive,
            String sort,
            String period,
            java.time.LocalDate from,
            java.time.LocalDate to,
            BigDecimal minPrice,
            BigDecimal maxPrice) {
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Khoảng giá không hợp lệ.");
        }
        List<SportProduct> matched = products.findAll().stream()
                .filter(p -> includeInactive || p.isActive())
                .filter(p -> matches(p.getName(), name))
                .filter(p -> matchesExact(p.getType(), type))
                .filter(p -> matchesExact(p.getSport(), sport))
                .filter(p -> brands == null || brands.isEmpty() || brands.stream().anyMatch(brand -> matchesExact(p.getBrand(), brand)))
                .filter(p -> matchesVariant(p, size, minPrice, maxPrice))
                .toList();
        matched.forEach(this::enrichProductStocks);
        if (sort == null || sort.isBlank()) return matched;
        if (!"best_selling".equalsIgnoreCase(sort.trim())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kiểu sắp xếp sản phẩm không hợp lệ.");
        }

        DateRange range = periodResolver.resolve(period, from, to);
        Map<Long, Long> soldByProduct = productSales.getCompletedSalesByProduct(range.from(), range.to());
        matched.forEach(product -> product.setQuantitySold(soldByProduct.getOrDefault(product.getId(), 0L)));
        return matched.stream()
                .sorted(java.util.Comparator.comparingLong(SportProduct::getQuantitySold).reversed()
                        .thenComparing(SportProduct::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<SportProductResponse> searchSellerCatalog(String query, String name, String sport, String sku, String size,
                                                                  BigDecimal minPrice, BigDecimal maxPrice,
                                                                  Pageable pageable) {
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Khoảng giá không hợp lệ.");
        }
        Page<Long> ids = products.searchSellerProductIds(clean(query), clean(name), clean(sport), clean(sku), clean(size),
                minPrice, maxPrice, pageable);
        if (ids.isEmpty()) {
            return new PageResponse<>(List.of(), ids.getNumber(), ids.getSize(),
                    ids.getTotalElements(), ids.getTotalPages());
        }

        Map<Long, SportProduct> productsById = new HashMap<>();
        products.findAllByIdIn(ids.getContent()).forEach(product -> productsById.put(product.getId(), product));
        List<SportProduct> pageProducts = ids.getContent().stream()
                .map(productsById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
        List<Long> variantIds = pageProducts.stream()
                .flatMap(product -> product.getVariants().stream())
                .map(ProductVariant::getId)
                .filter(java.util.Objects::nonNull)
                .toList();
        Map<Long, Integer> stocks = new HashMap<>();
        if (!variantIds.isEmpty()) {
            inventory.findByVariant_IdIn(variantIds)
                    .forEach(record -> stocks.put(record.getVariantId(), record.getQuantity()));
        }
        pageProducts.forEach(product -> product.getVariants().forEach(variant ->
                variant.setStock(stocks.getOrDefault(variant.getId(), 0))));

        Map<Long, SportProduct> ordered = new HashMap<>();
        pageProducts.forEach(product -> ordered.put(product.getId(), product));
        Page<SportProductResponse> response = new PageImpl<>(ids.getContent().stream()
                .map(ordered::get)
                .filter(java.util.Objects::nonNull)
                .map(SportProductResponse::from)
                .toList(), pageable, ids.getTotalElements());
        return PageResponse.from(response);
    }

    @Transactional(readOnly = true)
    public SportProduct getActiveProduct(Long id) {
        SportProduct product = products.findById(id)
                .filter(SportProduct::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        enrichProductStocks(product);
        return product;
    }

    @Transactional
    public SportProduct createProduct(SportProduct request) {
        validateProductFields(request);

        SportProduct product = new SportProduct();
        copyProductFields(request, product);
        product.setSportRecord(resolveSport(request.getSport()));
        product.setActive(true);

        SportProduct saved = products.saveAndFlush(product);
        Set<String> generatedSkus = new HashSet<>();
        List<ProductVariant> incomingVariants = request.getVariants() != null ? request.getVariants() : List.of();
        for (ProductVariant incoming : incomingVariants) {
            validateVariantFields(incoming);
            ProductVariant variant = new ProductVariant();
            copyVariantFields(incoming, variant);
            variant.setSku(generateSku(saved.getId(), incoming.getSizeLabel(), generatedSkus));
            variant.setSalespointProductId(null);
            variant.setProduct(saved);
            saved.getVariants().add(variant);
        }
        products.flush();
        for (ProductVariant variant : saved.getVariants()) {
            salespointCatalogSync.synchronize(saved, variant);
            saveStock(variant, variant.getStock());
        }
        products.saveAndFlush(saved);
        enrichProductStocks(saved);
        return saved;
    }

    @Transactional
    public SportProduct updateProduct(Long id, SportProduct request) {
        SportProduct existing = products.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        validateProductFields(request);
        copyProductFields(request, existing);
        existing.setSportRecord(resolveSport(request.getSport()));

        Map<Long, ProductVariant> existingById = new HashMap<>();
        for (ProductVariant variant : existing.getVariants()) {
            existingById.put(variant.getId(), variant);
        }

        List<ProductVariant> incomingList = request.getVariants() != null ? request.getVariants() : List.of();
        Set<String> generatedSkus = new HashSet<>();
        Set<Long> retainedIds = new HashSet<>();

        for (ProductVariant incoming : incomingList) {
            validateVariantFields(incoming);
            ProductVariant target = incoming.getId() != null ? existingById.get(incoming.getId()) : null;
            if (target != null) {
                copyVariantFields(incoming, target);
                retainedIds.add(target.getId());
            } else {
                ProductVariant created = new ProductVariant();
                copyVariantFields(incoming, created);
                created.setSku(generateSku(id, incoming.getSizeLabel(), generatedSkus));
                created.setSalespointProductId(null);
                created.setProduct(existing);
                existing.getVariants().add(created);
            }
        }

        List<ProductVariant> toRemove = existing.getVariants().stream()
                .filter(v -> v.getId() != null && !retainedIds.contains(v.getId()))
                .toList();
        for (ProductVariant removed : toRemove) {
            if (isVariantReferenced(removed.getId())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Không thể xóa biến thể (SKU: " + removed.getSku() + ") vì đã được đơn hàng hoặc phiếu nhập tham chiếu.");
            }
            salespointCatalog.remove(removed);
            inventory.deleteByVariant_Id(removed.getId());
            existing.getVariants().remove(removed);
        }

        SportProduct saved = products.saveAndFlush(existing);
        for (ProductVariant variant : saved.getVariants()) {
            salespointCatalogSync.synchronize(saved, variant);
            saveStock(variant, variant.getStock());
        }
        products.saveAndFlush(saved);
        enrichProductStocks(saved);
        return saved;
    }

    @Transactional
    public void deactivateProduct(Long id) {
        SportProduct product = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        product.getVariants().forEach(salespointCatalog::remove);
        product.setActive(false);
    }

    @Transactional(readOnly = true)
    public List<SportProductResponse> homeProducts(boolean bestSellers) {
        var selection = bestSellers ? products.findBestSellers() : products.findNewArrivals();
        selection.forEach(this::enrichProductStocks);
        return selection.stream().map(SportProductResponse::from).toList();
    }

    public void enrichProductStocks(SportProduct product) {
        if (product.getVariants() == null) return;
        for (ProductVariant variant : product.getVariants()) {
            variant.setStock(inventory.findByVariant_Id(variant.getId())
                    .map(Inventory::getQuantity)
                    .orElse(0));
        }
    }

    private void saveStock(ProductVariant variant, int quantity) {
        inventoryService.setAbsoluteStock(variant.getId(), quantity, "ADMIN_PRODUCT_UPDATE");
    }

    private Sport resolveSport(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Môn thể thao là bắt buộc.");
        }
        return sports.findByNameIgnoreCase(name.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Môn thể thao không tồn tại trong danh mục."));
    }

    private boolean matchesVariant(SportProduct product, String size, BigDecimal min, BigDecimal max) {
        if ((size == null || size.isBlank()) && min == null && max == null) return true;
        if (product.getVariants().isEmpty()) {
            return (size == null || size.isBlank()) && matchesPrice(product.getBasePrice(), min, max);
        }
        return product.getVariants().stream().anyMatch(variant ->
                matchesExact(variant.getSizeLabel(), size) && matchesPrice(variant.salePrice(), min, max));
    }

    private boolean matchesPrice(BigDecimal price, BigDecimal min, BigDecimal max) {
        return price != null && (min == null || price.compareTo(min) >= 0)
                && (max == null || price.compareTo(max) <= 0);
    }

    private boolean matches(String value, String filter) {
        return filter == null || filter.isBlank()
                || (value != null && value.toLowerCase().contains(filter.toLowerCase()));
    }

    private boolean matchesExact(String value, String filter) {
        return filter == null || filter.isBlank() || (value != null && value.equalsIgnoreCase(filter));
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void validateProductFields(SportProduct request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên sản phẩm là bắt buộc.");
        }
        if (request.getBrand() == null || request.getBrand().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thương hiệu là bắt buộc.");
        }
        if (request.getType() == null || !CATEGORIES.contains(request.getType().trim().toUpperCase())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Danh mục sản phẩm không hợp lệ.");
        }
        if (request.getBasePrice() == null || request.getBasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giá sản phẩm không được âm.");
        }
    }

    private void validateVariantFields(ProductVariant variant) {
        if (variant.getSizeLabel() == null || variant.getSizeLabel().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kích cỡ biến thể không được để trống.");
        }
        if (variant.getStock() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tồn kho biến thể không được âm.");
        }
        if (variant.getPriceOverride() != null && variant.getPriceOverride().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giá biến thể không được âm.");
        }
    }

    private void copyProductFields(SportProduct source, SportProduct target) {
        target.setName(source.getName().trim());
        target.setType(source.getType().trim().toUpperCase());
        String brand = source.getBrand().trim();
        brands.ensureExists(brand);
        target.setBrand(brand);
        target.setBasePrice(source.getBasePrice());
        target.setImageUrl(source.getImageUrl());
        target.setDescription(source.getDescription());
    }

    private void copyVariantFields(ProductVariant source, ProductVariant target) {
        target.setSizeLabel(source.getSizeLabel().trim());
        target.setPriceOverride(source.getPriceOverride());
        target.setStock(source.getStock());
    }

    private String generateSku(Long productId, String sizeLabel, Set<String> generatedSkus) {
        String sizeToken = sizeLabel.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9._-]+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("^-|-$", "");
        if (sizeToken.isEmpty()) sizeToken = "SIZE";

        String baseSku = "SP" + String.format(Locale.ROOT, "%03d", productId) + "-" + sizeToken;
        String candidate = baseSku;
        int suffix = 2;
        while (generatedSkus.contains(candidate.toLowerCase(Locale.ROOT))
                || variants.findBySkuIgnoreCase(candidate).isPresent()) {
            candidate = baseSku + "-" + suffix++;
        }
        generatedSkus.add(candidate.toLowerCase(Locale.ROOT));
        return candidate;
    }

    private boolean isVariantReferenced(Long variantId) {
        return countReferences("order_items", variantId) > 0
                || countReferences("inventory_import_items", variantId) > 0
                || countReferences("cart_items", variantId) > 0;
    }

    private long countReferences(String tableName, Long variantId) {
        Object result = entityManager
                .createNativeQuery("SELECT COUNT(*) FROM " + tableName + " WHERE variant_id = :variantId")
                .setParameter("variantId", variantId)
                .getSingleResult();
        return result instanceof Number number ? number.longValue() : 0L;
    }
}
