package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sportstore.config.ApiException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.javamoney.moneta.Money;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Quantity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final SportProductRepository products;
    private final ProductVariantRepository variants;
    private final SportCatalog sportCatalog;
    private final UniqueInventory<UniqueInventoryItem> uniqueInventory;

    @PersistenceContext
    private EntityManager entityManager;

    public CatalogService(SportProductRepository products,
                          ProductVariantRepository variants,
                          SportCatalog sportCatalog,
                          UniqueInventory<UniqueInventoryItem> uniqueInventory) {
        this.products = products;
        this.variants = variants;
        this.sportCatalog = sportCatalog;
        this.uniqueInventory = uniqueInventory;
    }

    @Transactional(readOnly = true)
    public List<SportProduct> searchActiveProducts(String name, String type, String sport, String brand, String size) {
        List<SportProduct> matched = products.findAll().stream()
                .filter(SportProduct::isActive)
                .filter(p -> name == null || name.isBlank() || (p.getName() != null && p.getName().toLowerCase().contains(name.toLowerCase())))
                .filter(p -> type == null || type.isBlank() || (p.getType() != null && p.getType().equalsIgnoreCase(type)))
                .filter(p -> sport == null || sport.isBlank() || (p.getSport() != null && p.getSport().equalsIgnoreCase(sport)))
                .filter(p -> brand == null || brand.isBlank() || (p.getBrand() != null && p.getBrand().equalsIgnoreCase(brand)))
                .filter(p -> size == null || size.isBlank() || p.getVariants().stream()
                        .anyMatch(v -> v.getSizeLabel() != null && v.getSizeLabel().equalsIgnoreCase(size)))
                .toList();
        matched.forEach(this::enrichProductStocks);
        return matched;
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
        product.setActive(true);

        if (request.getVariants() != null) {
            Set<String> seenSkus = new HashSet<>();
            for (ProductVariant incoming : request.getVariants()) {
                validateVariantFields(incoming);
                String trimmedSku = incoming.getSku().trim();
                String skuKey = trimmedSku.toLowerCase();
                if (!seenSkus.add(skuKey)) {
                    throw new ApiException(HttpStatus.CONFLICT, "SKU bị trùng trong danh sách biến thể: " + trimmedSku);
                }
                if (variants.findBySkuIgnoreCase(trimmedSku).isPresent()
                        || sportCatalog.findBySkuIgnoreCase(trimmedSku).isPresent()) {
                    throw new ApiException(HttpStatus.CONFLICT, "SKU đã tồn tại: " + trimmedSku);
                }

                ProductVariant variant = new ProductVariant();
                variant.setSku(trimmedSku);
                variant.setSizeLabel(incoming.getSizeLabel().trim());
                variant.setPriceOverride(incoming.getPriceOverride());
                variant.setStock(incoming.getStock());
                variant.setProduct(product);

                SportCatalogItem catalogItem = createCatalogEntry(product, variant, incoming.getStock());
                variant.setSalespointProductId(catalogItem.getId().toString());

                product.getVariants().add(variant);
            }
        }

        SportProduct saved = products.save(product);
        enrichProductStocks(saved);
        return saved;
    }

    @Transactional
    public SportProduct updateProduct(Long id, SportProduct request) {
        SportProduct existing = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));

        validateProductFields(request);
        copyProductFields(request, existing);

        Map<Long, ProductVariant> existingById = new HashMap<>();
        for (ProductVariant v : existing.getVariants()) {
            if (v.getId() != null) {
                existingById.put(v.getId(), v);
            }
        }

        List<ProductVariant> incomingList = request.getVariants() != null ? request.getVariants() : List.of();
        Set<String> seenSkus = new HashSet<>();
        Set<Long> retainedIds = new HashSet<>();

        for (ProductVariant incoming : incomingList) {
            validateVariantFields(incoming);
            String trimmedSku = incoming.getSku().trim();
            String skuKey = trimmedSku.toLowerCase();
            if (!seenSkus.add(skuKey)) {
                throw new ApiException(HttpStatus.CONFLICT, "SKU bị trùng trong danh sách biến thể: " + trimmedSku);
            }

            if (incoming.getId() != null && existingById.containsKey(incoming.getId())) {
                ProductVariant target = existingById.get(incoming.getId());
                variants.findBySkuIgnoreCase(trimmedSku).ifPresent(other -> {
                    if (!other.getId().equals(target.getId())) {
                        throw new ApiException(HttpStatus.CONFLICT, "SKU đã tồn tại: " + trimmedSku);
                    }
                });
                target.setSku(trimmedSku);
                target.setSizeLabel(incoming.getSizeLabel().trim());
                target.setPriceOverride(incoming.getPriceOverride());
                target.setStock(incoming.getStock());

                syncCatalogAndInventoryForVariant(existing, target, incoming.getStock());
                retainedIds.add(target.getId());
            } else {
                if (variants.findBySkuIgnoreCase(trimmedSku).isPresent()
                        || sportCatalog.findBySkuIgnoreCase(trimmedSku).isPresent()) {
                    throw new ApiException(HttpStatus.CONFLICT, "SKU đã tồn tại: " + trimmedSku);
                }
                ProductVariant created = new ProductVariant();
                created.setSku(trimmedSku);
                created.setSizeLabel(incoming.getSizeLabel().trim());
                created.setPriceOverride(incoming.getPriceOverride());
                created.setStock(incoming.getStock());
                created.setProduct(existing);

                SportCatalogItem catalogItem = createCatalogEntry(existing, created, incoming.getStock());
                created.setSalespointProductId(catalogItem.getId().toString());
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
            deleteCatalogAndInventoryForVariant(removed);
            existing.getVariants().remove(removed);
        }

        SportProduct saved = products.save(existing);
        enrichProductStocks(saved);
        return saved;
    }

    @Transactional
    public void deactivateProduct(Long id) {
        SportProduct product = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + id));
        product.setActive(false);
        products.save(product);
    }

    public void enrichProductStocks(SportProduct product) {
        if (product.getVariants() == null) return;
        for (ProductVariant variant : product.getVariants()) {
            variant.setStock(readStockFromSalespoint(variant));
        }
    }

    public int readStockFromSalespoint(ProductVariant variant) {
        if (variant.getSalespointProductId() == null || variant.getSalespointProductId().isBlank()) {
            return variant.getStock();
        }
        return uniqueInventory.findByProductIdentifier(ProductIdentifier.of(variant.getSalespointProductId()))
                .map(item -> item.getQuantity().getAmount().intValue())
                .orElse(0);
    }

    private SportCatalogItem createCatalogEntry(SportProduct product, ProductVariant variant, int initialStock) {
        BigDecimal effectivePrice = variant.getPriceOverride() != null ? variant.getPriceOverride() : product.getBasePrice();
        SportCatalogItem item = new SportCatalogItem(
                product.getName() + " - " + variant.getSizeLabel(),
                Money.of(effectivePrice, "VND"),
                variant.getSku(),
                variant.getSizeLabel(),
                product.getType(),
                product.getSport(),
                product.getBrand()
        );
        SportCatalogItem savedItem = sportCatalog.save(item);
        uniqueInventory.save(new UniqueInventoryItem(savedItem, Quantity.of(initialStock)));
        return savedItem;
    }

    private void syncCatalogAndInventoryForVariant(SportProduct product, ProductVariant variant, int targetStock) {
        if (variant.getSalespointProductId() == null || variant.getSalespointProductId().isBlank()) {
            SportCatalogItem createdItem = createCatalogEntry(product, variant, targetStock);
            variant.setSalespointProductId(createdItem.getId().toString());
            return;
        }
        ProductIdentifier productId = ProductIdentifier.of(variant.getSalespointProductId());
        SportCatalogItem item = sportCatalog.findById(productId)
                .orElseGet(() -> createCatalogEntry(product, variant, targetStock));

        BigDecimal effectivePrice = variant.getPriceOverride() != null ? variant.getPriceOverride() : product.getBasePrice();
        item.setName(product.getName() + " - " + variant.getSizeLabel());
        item.setPrice(Money.of(effectivePrice, "VND"));
        item.setSku(variant.getSku());
        item.setSizeLabel(variant.getSizeLabel());
        item.syncCategories(product.getType(), product.getSport(), product.getBrand());
        sportCatalog.save(item);

        UniqueInventoryItem invItem = uniqueInventory.findByProductIdentifier(item.getId())
                .orElseGet(() -> new UniqueInventoryItem(item, Quantity.of(0)));
        int current = invItem.getQuantity().getAmount().intValue();
        int diff = targetStock - current;
        if (diff > 0) {
            invItem.increaseQuantity(Quantity.of(diff));
            uniqueInventory.save(invItem);
        } else if (diff < 0) {
            invItem.decreaseQuantity(Quantity.of(-diff));
            uniqueInventory.save(invItem);
        } else if (invItem.isNew()) {
            uniqueInventory.save(invItem);
        }
    }

    private void deleteCatalogAndInventoryForVariant(ProductVariant variant) {
        if (variant.getSalespointProductId() == null || variant.getSalespointProductId().isBlank()) {
            return;
        }
        ProductIdentifier productId = ProductIdentifier.of(variant.getSalespointProductId());
        uniqueInventory.findByProductIdentifier(productId).ifPresent(uniqueInventory::delete);
        sportCatalog.findById(productId).ifPresent(sportCatalog::delete);
    }

    private void validateProductFields(SportProduct request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên sản phẩm là bắt buộc.");
        }
        if (request.getBasePrice() == null || request.getBasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giá sản phẩm không được âm.");
        }
    }

    private void validateVariantFields(ProductVariant variant) {
        if (variant.getSku() == null || variant.getSku().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SKU biến thể không được để trống.");
        }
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
        target.setType(source.getType() != null ? source.getType().trim() : null);
        target.setSport(source.getSport() != null ? source.getSport().trim() : null);
        target.setBrand(source.getBrand() != null ? source.getBrand().trim() : null);
        target.setBasePrice(source.getBasePrice());
        target.setImageUrl(source.getImageUrl());
        target.setDescription(source.getDescription());
    }

    private boolean isVariantReferenced(Long variantId) {
        return countReferences("order_items", variantId) > 0
                || countReferences("inventory_import_items", variantId) > 0;
    }

    private long countReferences(String tableName, Long variantId) {
        try {
            Object result = entityManager
                    .createNativeQuery("SELECT COUNT(*) FROM " + tableName + " WHERE variant_id = :variantId")
                    .setParameter("variantId", variantId)
                    .getSingleResult();
            return result instanceof Number n ? n.longValue() : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
