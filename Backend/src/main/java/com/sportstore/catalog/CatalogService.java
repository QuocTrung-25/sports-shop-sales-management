package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.sportstore.config.ApiException;
import com.sportstore.inventory.InventoryRepository;
import com.sportstore.inventory.InventoryService;
import com.sportstore.reporting.ReportingPeriodResolver;
import com.sportstore.reporting.ReportingPeriodResolver.DateRange;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private static final Set<String> CATEGORIES = Set.of("CLOTHING", "BALL", "EQUIPMENT", "ACCESSORY", "SHOES");
    private static final Set<String> SALES_CHANNELS = Set.of("ONLINE", "POS", "BOTH");

    private final SportProductRepository products;
    private final ProductVariantRepository variants;
    private final SportRepository sports;
    private final BrandRepository brands;
    private final InventoryRepository inventory;
    private final InventoryService inventoryService;
    private final SalespointCatalogSyncService salespointCatalogSync;
    private final ProductSalesRepository productSales;
    private final ReportingPeriodResolver periodResolver;
    private final UserAccountRepository accounts;

    @PersistenceContext
    private EntityManager entityManager;

    public CatalogService(SportProductRepository products,
                          ProductVariantRepository variants,
                          SportRepository sports,
                          BrandRepository brands,
                          InventoryRepository inventory,
                          InventoryService inventoryService,
                          SalespointCatalogSyncService salespointCatalogSync,
                          ProductSalesRepository productSales,
                          ReportingPeriodResolver periodResolver,
                          UserAccountRepository accounts) {
        this.products = products;
        this.variants = variants;
        this.sports = sports;
        this.brands = brands;
        this.inventory = inventory;
        this.inventoryService = inventoryService;
        this.salespointCatalogSync = salespointCatalogSync;
        this.productSales = productSales;
        this.periodResolver = periodResolver;
        this.accounts = accounts;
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
        List<SportProduct> matched = products.findAllWithOwner().stream()
                .filter(p -> includeInactive || p.isActive())
                .filter(p -> includeInactive || availableOn(p, "ONLINE"))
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
    public SportProduct getActiveProduct(Long id) {
        SportProduct product = products.findByIdWithOwner(id)
                .filter(p -> p.isActive() && availableOn(p, "ONLINE"))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        enrichProductStocks(product);
        return product;
    }

    @Transactional
    public SportProduct createProduct(SportProduct request) {
        return createProduct(request, null);
    }

    @Transactional
    public SportProduct createSellerProduct(SportProduct request, String username) {
        return createProduct(request, requireSellerId(username));
    }

    private SportProduct createProduct(SportProduct request, Long sellerId) {
        validateProductFields(request);
        if (request.getVariants() == null || request.getVariants().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Sản phẩm cần ít nhất một biến thể để đồng bộ Salespoint.");
        }

        SportProduct product = new SportProduct();
        copyProductFields(request, product);
        if (sellerId == null) product.setSalesChannel("ONLINE");
        product.setSportRecord(resolveSport(request.getSport()));
        product.setSellerId(sellerId);
        product.setActive(true);

        SportProduct saved = products.saveAndFlush(product);
        Set<String> generatedSkus = new HashSet<>();
        List<ProductVariant> incomingVariants = request.getVariants() != null ? request.getVariants() : List.of();
        for (ProductVariant incoming : incomingVariants) {
            validateVariantFields(incoming, request.getBasePrice(), sellerId != null, sellerId != null);
            ProductVariant variant = new ProductVariant();
            copyVariantFields(incoming, variant);
            if (sellerId == null) {
                variant.setStock(0);
                variant.setPriceOverride(null);
            }
            variant.setSku(generateSku(saved.getId(), incoming.getSizeLabel(), generatedSkus));
            variant.setSalespointProductId(null);
            variant.setProduct(saved);
            salespointCatalogSync.synchronize(saved, variant, variant.getStock());
            saved.getVariants().add(variant);
        }
        products.saveAndFlush(saved);
        for (ProductVariant variant : saved.getVariants()) {
            saveStock(variant, variant.getStock());
        }
        enrichProductStocks(saved);
        return saved;
    }

    @Transactional
    public SportProduct updateProduct(Long id, SportProduct request) {
        return updateProduct(id, request, null);
    }

    @Transactional
    public SportProduct updateSellerProduct(Long id, SportProduct request, String username) {
        return updateProduct(id, request, requireSellerId(username));
    }

    private SportProduct updateProduct(Long id, SportProduct request, Long requiredSellerId) {
        SportProduct existing = products.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        if (requiredSellerId != null && !requiredSellerId.equals(existing.getSellerId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm thuộc gian hàng của bạn.");
        }
        enrichProductStocks(existing);
        Map<Long, Integer> currentStockByVariant = new HashMap<>();
        existing.getVariants().forEach(variant -> currentStockByVariant.put(variant.getId(), variant.getStock()));
        validateProductFields(request);
        if (request.getVariants() != null && request.getVariants().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Sản phẩm cần ít nhất một biến thể để đồng bộ Salespoint.");
        }
        copyProductFields(request, existing);
        if (existing.getSellerId() == null) existing.setSalesChannel("ONLINE");
        existing.setSportRecord(resolveSport(request.getSport()));

        Map<Long, ProductVariant> existingById = new HashMap<>();
        for (ProductVariant variant : existing.getVariants()) {
            existingById.put(variant.getId(), variant);
        }

        List<ProductVariant> incomingList = request.getVariants() != null
                ? request.getVariants() : existing.getVariants();
        if (incomingList.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Sản phẩm cần ít nhất một biến thể để đồng bộ Salespoint.");
        }
        Set<String> generatedSkus = new HashSet<>();
        Set<Long> retainedIds = new HashSet<>();
        Set<ProductVariant> synchronizedNewVariants = new HashSet<>();

        for (ProductVariant incoming : incomingList) {
            ProductVariant target = incoming.getId() != null ? existingById.get(incoming.getId()) : null;
            validateVariantFields(incoming, request.getBasePrice(),
                    requiredSellerId != null && target == null, existing.getSellerId() != null);
            if (target != null) {
                copyVariantFields(incoming, target);
                if (existing.getSellerId() == null) target.setPriceOverride(null);
                if (requiredSellerId == null) target.setStock(currentStockByVariant.getOrDefault(target.getId(), 0));
                retainedIds.add(target.getId());
            } else {
                ProductVariant created = new ProductVariant();
                copyVariantFields(incoming, created);
                if (existing.getSellerId() == null) created.setPriceOverride(null);
                if (requiredSellerId == null) created.setStock(0);
                created.setSku(generateSku(id, incoming.getSizeLabel(), generatedSkus));
                created.setSalespointProductId(null);
                created.setProduct(existing);
                salespointCatalogSync.synchronize(existing, created, created.getStock());
                existing.getVariants().add(created);
                synchronizedNewVariants.add(created);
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
            salespointCatalogSync.remove(removed);
            inventory.deleteByVariant_Id(removed.getId());
            existing.getVariants().remove(removed);
        }

        for (ProductVariant variant : existing.getVariants()) {
            if (!synchronizedNewVariants.contains(variant)) {
                salespointCatalogSync.synchronize(existing, variant, variant.getStock());
            }
        }
        SportProduct saved = products.saveAndFlush(existing);
        for (ProductVariant variant : saved.getVariants()) {
            saveStock(variant, variant.getStock());
        }
        enrichProductStocks(saved);
        return saved;
    }

    @Transactional
    public void deactivateProduct(Long id) {
        deactivateProduct(id, null);
    }

    @Transactional
    public void deactivateSellerProduct(Long id, String username) {
        deactivateProduct(id, requireSellerId(username));
    }

    private void deactivateProduct(Long id, Long requiredSellerId) {
        SportProduct product = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        if (requiredSellerId != null && !requiredSellerId.equals(product.getSellerId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm thuộc gian hàng của bạn.");
        }
        product.setActive(false);
    }

    @Transactional(readOnly = true)
    public List<SportProductResponse> sellerProducts(String username) {
        return sellerProducts(username, null);
    }

    @Transactional(readOnly = true)
    public List<SportProductResponse> sellerProducts(String username, String channel) {
        Long sellerId = requireSellerId(username);
        String requestedChannel = channel == null || channel.isBlank()
                ? null : channel.trim().toUpperCase(Locale.ROOT);
        if (requestedChannel != null && !Set.of("ONLINE", "POS").contains(requestedChannel)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kênh bán cần là ONLINE hoặc POS.");
        }
        List<SportProduct> owned = products.findBySellerIdOrderByIdDesc(sellerId);
        owned.forEach(this::enrichProductStocks);
        return owned.stream()
                .filter(product -> requestedChannel == null || availableOn(product, requestedChannel))
                .map(SportProductResponse::from)
                .toList();
    }

    private Long requireSellerId(String username) {
        UserAccount seller = accounts.findByUsername(username)
                .filter(UserAccount::isEnabled)
                .filter(account -> "ROLE_SELLER".equals(account.getRole()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Tài khoản seller không hợp lệ."));
        return seller.getId();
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
            variant.setStock(inventoryService.getStock(variant));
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
            BigDecimal basePrice = product.getBasePrice();
            BigDecimal onlinePrice = basePrice == null ? null
                    : basePrice.multiply(product.getSellerId() == null
                            ? new BigDecimal("1.02") : new BigDecimal("1.05"))
                            .setScale(2, java.math.RoundingMode.HALF_UP);
            return (size == null || size.isBlank()) && matchesPrice(onlinePrice, min, max);
        }
        return product.getVariants().stream().anyMatch(variant ->
                matchesExact(variant.getSizeLabel(), size) && matchesPrice(variant.onlinePrice(), min, max));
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

    private boolean availableOn(SportProduct product, String channel) {
        return product.getSalesChannel() == null || "BOTH".equals(product.getSalesChannel())
                || channel.equals(product.getSalesChannel());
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
        if (request.getImageUrl() == null || request.getImageUrl().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ảnh sản phẩm là bắt buộc.");
        }
        if (request.getImageUrl().trim().length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Đường dẫn ảnh không được dài quá 500 ký tự.");
        }
        String salesChannel = request.getSalesChannel() == null
                ? "BOTH" : request.getSalesChannel().trim().toUpperCase(Locale.ROOT);
        if (!SALES_CHANNELS.contains(salesChannel)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kênh bán sản phẩm không hợp lệ.");
        }
    }

    private void validateVariantFields(ProductVariant variant, BigDecimal basePrice,
                                       boolean requirePositiveStock, boolean validateSellerPrice) {
        if (variant.getSizeLabel() == null || variant.getSizeLabel().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kích cỡ biến thể không được để trống.");
        }
        if (variant.getStock() < 0 || (requirePositiveStock && variant.getStock() == 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    requirePositiveStock ? "Tồn kho ban đầu phải lớn hơn 0." : "Tồn kho biến thể không được âm.");
        }
        if (validateSellerPrice && variant.getPriceOverride() != null
                && variant.getPriceOverride().compareTo(basePrice) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giá riêng phải lớn hơn giá cơ bản.");
        }
    }

    private void copyProductFields(SportProduct source, SportProduct target) {
        target.setName(source.getName().trim());
        target.setType(source.getType().trim().toUpperCase());
        String brand = source.getBrand().trim();
        brands.ensureExists(brand);
        target.setBrand(brand);
        target.setBasePrice(source.getBasePrice());
        target.setSalesChannel(source.getSalesChannel() == null
                ? "BOTH" : source.getSalesChannel().trim().toUpperCase(Locale.ROOT));
        target.setImageUrl(source.getImageUrl().trim());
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
