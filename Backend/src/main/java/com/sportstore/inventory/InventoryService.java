package com.sportstore.inventory;

import java.util.List;
import java.util.Optional;

import com.sportstore.config.ApiException;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SalespointCatalogSyncService;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Metric;
import org.salespointframework.quantity.Quantity;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final ProductVariantRepository variants;
    private final SportProductRepository products;
    private final InventoryRepository inventory;
    private final UniqueInventory<UniqueInventoryItem> salespointInventory;
    private final SalespointCatalogSyncService salespointCatalogSync;
    private final UserAccountRepository accounts;

    public InventoryService(ProductVariantRepository variants,
                            SportProductRepository products,
                            InventoryRepository inventory,
                            UniqueInventory<UniqueInventoryItem> salespointInventory,
                            SalespointCatalogSyncService salespointCatalogSync,
                            UserAccountRepository accounts) {
        this.variants = variants;
        this.products = products;
        this.inventory = inventory;
        this.salespointInventory = salespointInventory;
        this.salespointCatalogSync = salespointCatalogSync;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<ProductVariant> getAllInventory() {
        List<ProductVariant> list = variants.findAllWithOwnedProduct();
        list.forEach(this::populateStock);
        return list;
    }

    @Transactional(readOnly = true)
    public List<ProductVariant> getProductInventory(Long productId) {
        return products.findByIdWithOwner(productId)
                .map(product -> {
                    List<ProductVariant> list = List.copyOf(product.getVariants());
                    list.forEach(this::populateStock);
                    return list;
                })
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + productId));
    }

    @Transactional(readOnly = true)
    public ProductVariant getVariantInventory(Long variantId) {
        ProductVariant variant = variants.findById(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));
        if (!products.hasOwner(variant.getProduct().getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm có chủ sở hữu hợp lệ.");
        }
        populateStock(variant);
        return variant;
    }

    @Transactional(readOnly = true)
    public int getStock(Long variantId) {
        ProductVariant variant = variants.findById(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Không tìm thấy biến thể với ID: " + variantId));
        return getStock(variant);
    }

    @Transactional(readOnly = true)
    public int getStock(ProductVariant variant) {
        Optional<UniqueInventoryItem> item = findSalespointInventoryItem(variant);
        if (item.isPresent()) {
            return salespointQuantity(item.get(), variant);
        }

        int legacyStock = getLegacyStock(variant);
        log.warn("Salespoint inventory is missing for SKU {}; serving legacy mirror stock {} until it is repaired.",
                variant.getSku(), legacyStock);
        return legacyStock;
    }

    @Transactional(readOnly = true)
    public List<Inventory> getLowStock() {
        List<ProductVariant> ownedVariants = variants.findAllWithOwnedProduct();
        if (ownedVariants.isEmpty()) return List.of();

        var recordsByVariantId = inventory.findAllWithVariantByVariantIdIn(
                        ownedVariants.stream().map(ProductVariant::getId).toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(record -> record.getVariant().getId(), record -> record));
        return ownedVariants.stream()
                .map(variant -> recordsByVariantId.computeIfAbsent(variant.getId(), ignored -> {
                    Inventory record = new Inventory();
                    record.setVariant(variant);
                    return record;
                }))
                .map(record -> {
                    record.setQuantity(getStock(record.getVariant()));
                    return record;
                })
                .filter(record -> record.getQuantity() <= record.getMinStockThreshold())
                .sorted(java.util.Comparator.comparingInt(Inventory::getQuantity)
                        .thenComparing(record -> record.getVariant().getSku()))
                .toList();
    }

    @Transactional
    public void setMinStockThreshold(Long variantId, int threshold) {
        if (threshold < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngưỡng cảnh báo tồn kho không được âm.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Không tìm thấy biến thể với ID: " + variantId));
        Inventory record = getOrCreateInventory(variant, getStock(variant));
        record.setMinStockThreshold(threshold);
        inventory.save(record);
    }

    @Transactional
    public ProductVariant setAbsoluteStock(Long variantId, int newStock, String reason) {
        if (newStock < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng tồn kho không được âm.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));
        setStock(variant, newStock);
        return variant;
    }

    @Transactional
    public ProductVariant setSellerStock(Long variantId, int newStock, String username) {
        UserAccount seller = accounts.findByUsername(username)
                .filter(UserAccount::isEnabled)
                .filter(account -> "ROLE_SELLER".equals(account.getRole()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Tài khoản seller không hợp lệ."));
        ProductVariant variant = variants.findById(variantId)
                .filter(value -> seller.getId().equals(value.getProduct().getSellerId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Không tìm thấy biến thể thuộc gian hàng của bạn."));
        return setAbsoluteStock(variant.getId(), newStock, "SELLER_MANUAL_UPDATE");
    }

    @Transactional
    public ProductVariant addStock(Long variantId, int quantity, String reason) {
        if (quantity <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng cộng tồn phải lớn hơn 0.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));
        UniqueInventoryItem item = requireSalespointInventoryItem(variant);
        int currentStock = salespointQuantity(item, variant);
        if (quantity > Integer.MAX_VALUE - currentStock) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng tồn kho vượt giới hạn cho phép.");
        }
        setStock(variant, currentStock + quantity, item);
        return variant;
    }

    @Transactional
    public ProductVariant deductStock(Long variantId, int quantity, String reason) {
        if (quantity <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng trừ tồn phải lớn hơn 0.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));
        UniqueInventoryItem item = requireSalespointInventoryItem(variant);
        int currentStock = salespointQuantity(item, variant);
        if (currentStock < quantity) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Không đủ tồn kho cho SKU " + variant.getSku() + " (hiện có: " + currentStock + ").");
        }
        setStock(variant, currentStock - quantity, item);
        return variant;
    }

    private Inventory getOrCreateInventory(ProductVariant variant, int stock) {
        return inventory.findByVariantIdForUpdate(variant.getId())
                .orElseGet(() -> {
                    Inventory record = new Inventory();
                    record.setVariant(variant);
                    record.setQuantity(stock);
                    return record;
                });
    }

    private void populateStock(ProductVariant variant) {
        variant.setStock(getStock(variant));
    }

    private void setStock(ProductVariant variant, int quantity) {
        UniqueInventoryItem item = requireSalespointInventoryItem(variant);
        setStock(variant, quantity, item);
    }

    private void setStock(ProductVariant variant, int quantity, UniqueInventoryItem item) {
        int currentStock = salespointQuantity(item, variant);
        long difference = (long) quantity - currentStock;
        if (difference > 0) {
            item.increaseQuantity(Quantity.of(difference, item.getQuantity().getMetric()));
        } else if (difference < 0) {
            item.decreaseQuantity(Quantity.of(-difference, item.getQuantity().getMetric()));
        }
        salespointInventory.save(item);

        Inventory record = getOrCreateInventory(variant, quantity);
        record.setQuantity(quantity);
        inventory.save(record);
        variant.setStock(quantity);
    }

    private UniqueInventoryItem requireSalespointInventoryItem(ProductVariant variant) {
        Optional<UniqueInventoryItem> mappedItem = findSalespointInventoryItem(variant);
        if (mappedItem.isEmpty()) {
            salespointCatalogSync.synchronize(variant.getProduct(), variant, getLegacyStock(variant));
            mappedItem = findSalespointInventoryItem(variant);
        }
        return mappedItem.orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                "Không thể khởi tạo mặt hàng tồn kho Salespoint cho SKU " + variant.getSku() + "."));
    }

    private int getLegacyStock(ProductVariant variant) {
        int stock = inventory.findByVariant_Id(variant.getId())
                .map(Inventory::getQuantity)
                .orElse(0);
        if (stock < 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Tồn kho bản cũ không hợp lệ cho SKU " + variant.getSku() + ".");
        }
        return stock;
    }

    private int salespointQuantity(UniqueInventoryItem item, ProductVariant variant) {
        Quantity quantity = item.getQuantity();
        if (quantity == null || quantity.getAmount() == null || !Metric.UNIT.equals(quantity.getMetric())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Đơn vị tồn kho Salespoint không hợp lệ cho SKU " + variant.getSku() + ".");
        }
        try {
            int stock = Math.toIntExact(quantity.getAmount().longValueExact());
            if (stock < 0) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Tồn kho Salespoint âm cho SKU " + variant.getSku() + ".");
            }
            return stock;
        } catch (ArithmeticException exception) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Tồn kho Salespoint không phải số nguyên hợp lệ cho SKU " + variant.getSku() + ".");
        }
    }

    private Optional<UniqueInventoryItem> findSalespointInventoryItem(ProductVariant variant) {
        String productId = variant.getSalespointProductId();
        return productId == null || productId.isBlank()
                ? Optional.empty()
                : salespointInventory.findByProductIdentifier(ProductIdentifier.of(productId));
    }
}
