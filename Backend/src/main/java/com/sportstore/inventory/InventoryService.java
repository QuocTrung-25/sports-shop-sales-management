package com.sportstore.inventory;

import java.math.BigDecimal;
import java.util.List;

import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportCatalog;
import com.sportstore.catalog.SportCatalogItem;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.config.ApiException;
import org.javamoney.moneta.Money;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Quantity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final ProductVariantRepository variants;
    private final SportProductRepository products;
    private final SportCatalog sportCatalog;
    private final UniqueInventory<UniqueInventoryItem> uniqueInventory;
    private final InventoryTransactionRepository transactions;

    public InventoryService(ProductVariantRepository variants,
                            SportProductRepository products,
                            SportCatalog sportCatalog,
                            UniqueInventory<UniqueInventoryItem> uniqueInventory,
                            InventoryTransactionRepository transactions) {
        this.variants = variants;
        this.products = products;
        this.sportCatalog = sportCatalog;
        this.uniqueInventory = uniqueInventory;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public List<ProductVariant> getAllInventory() {
        List<ProductVariant> list = variants.findAll();
        list.forEach(this::populateStockFromSalespoint);
        return list;
    }

    @Transactional(readOnly = true)
    public List<ProductVariant> getProductInventory(Long productId) {
        return products.findById(productId)
                .map(product -> {
                    List<ProductVariant> list = List.copyOf(product.getVariants());
                    list.forEach(this::populateStockFromSalespoint);
                    return list;
                })
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm với ID: " + productId));
    }

    @Transactional(readOnly = true)
    public ProductVariant getVariantInventory(Long variantId) {
        ProductVariant variant = variants.findById(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));
        populateStockFromSalespoint(variant);
        return variant;
    }

    /**
     * Cập nhật tồn kho tuyệt đối (Admin) thông qua Salespoint UniqueInventory.
     */
    @Transactional
    public ProductVariant setAbsoluteStock(Long variantId, int newStock, String reason) {
        if (newStock < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng tồn kho không được âm.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));

        UniqueInventoryItem item = getOrCreateSalespointInventoryItem(variant);
        int currentStock = item.getQuantity().getAmount().intValue();
        int diff = newStock - currentStock;

        if (diff > 0) {
            item.increaseQuantity(Quantity.of(diff));
            uniqueInventory.save(item);
        } else if (diff < 0) {
            item.decreaseQuantity(Quantity.of(-diff));
            uniqueInventory.save(item);
        }

        variant.setStock(newStock);
        if (diff != 0) {
            recordTransaction(variant, diff, reason != null && !reason.isBlank() ? reason : "MANUAL_SET_STOCK");
        }
        return variant;
    }

    /**
     * Cộng tồn kho khi nhập hàng hoặc hoàn trả đơn hàng thông qua Salespoint UniqueInventory.
     */
    @Transactional
    public ProductVariant addStock(Long variantId, int quantity, String reason) {
        if (quantity <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng cộng tồn phải lớn hơn 0.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));

        UniqueInventoryItem item = getOrCreateSalespointInventoryItem(variant);
        item.increaseQuantity(Quantity.of(quantity));
        UniqueInventoryItem savedItem = uniqueInventory.save(item);

        int updatedStock = savedItem.getQuantity().getAmount().intValue();
        variant.setStock(updatedStock);
        recordTransaction(variant, quantity, reason != null && !reason.isBlank() ? reason : "RESTOCK");
        return variant;
    }

    /**
     * Trừ tồn kho cho Seller sử dụng trong transaction xử lý đơn hàng thông qua Salespoint UniqueInventory.
     */
    @Transactional
    public ProductVariant deductStock(Long variantId, int quantity, String reason) {
        if (quantity <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng trừ tồn phải lớn hơn 0.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));

        UniqueInventoryItem item = getOrCreateSalespointInventoryItem(variant);
        Quantity requested = Quantity.of(quantity);
        if (!item.hasSufficientQuantity(requested)) {
            int current = item.getQuantity().getAmount().intValue();
            throw new ApiException(HttpStatus.CONFLICT,
                    "Không đủ tồn kho cho SKU " + variant.getSku() + " (hiện có: " + current + ").");
        }

        item.decreaseQuantity(requested);
        UniqueInventoryItem savedItem = uniqueInventory.save(item);

        int updatedStock = savedItem.getQuantity().getAmount().intValue();
        variant.setStock(updatedStock);
        recordTransaction(variant, -quantity, reason != null && !reason.isBlank() ? reason : "ORDER_DEDUCT");
        return variant;
    }

    private void populateStockFromSalespoint(ProductVariant variant) {
        if (variant.getSalespointProductId() == null || variant.getSalespointProductId().isBlank()) {
            variant.setStock(0);
            return;
        }
        int stock = uniqueInventory.findByProductIdentifier(ProductIdentifier.of(variant.getSalespointProductId()))
                .map(item -> item.getQuantity().getAmount().intValue())
                .orElse(0);
        variant.setStock(stock);
    }

    private UniqueInventoryItem getOrCreateSalespointInventoryItem(ProductVariant variant) {
        if (variant.getSalespointProductId() != null && !variant.getSalespointProductId().isBlank()) {
            ProductIdentifier spId = ProductIdentifier.of(variant.getSalespointProductId());
            var existing = uniqueInventory.findByProductIdentifier(spId);
            if (existing.isPresent()) {
                return existing.get();
            }
            SportCatalogItem catalogItem = sportCatalog.findById(spId)
                    .orElseGet(() -> createAndSaveCatalogItem(variant));
            variant.setSalespointProductId(catalogItem.getId().toString());
            variants.save(variant);
            return uniqueInventory.save(new UniqueInventoryItem(catalogItem, Quantity.of(0)));
        }

        SportCatalogItem catalogItem = sportCatalog.findBySkuIgnoreCase(variant.getSku())
                .orElseGet(() -> createAndSaveCatalogItem(variant));
        variant.setSalespointProductId(catalogItem.getId().toString());
        variants.save(variant);
        return uniqueInventory.findByProductIdentifier(catalogItem.getId())
                .orElseGet(() -> uniqueInventory.save(new UniqueInventoryItem(catalogItem, Quantity.of(0))));
    }

    private SportCatalogItem createAndSaveCatalogItem(ProductVariant variant) {
        SportProduct product = variant.getProduct();
        BigDecimal price = variant.getPriceOverride() != null
                ? variant.getPriceOverride()
                : (product != null && product.getBasePrice() != null ? product.getBasePrice() : BigDecimal.ZERO);
        String name = (product != null ? product.getName() : "Product") + " - " + variant.getSizeLabel();
        SportCatalogItem item = new SportCatalogItem(
                name,
                Money.of(price, "VND"),
                variant.getSku(),
                variant.getSizeLabel(),
                product != null ? product.getType() : null,
                product != null ? product.getSport() : null,
                product != null ? product.getBrand() : null
        );
        return sportCatalog.save(item);
    }

    private void recordTransaction(ProductVariant variant, int quantityChange, String reason) {
        InventoryTransaction tx = new InventoryTransaction();
        tx.setVariant(variant);
        tx.setQuantityChange(quantityChange);
        tx.setReason(reason);
        transactions.save(tx);
    }
}
