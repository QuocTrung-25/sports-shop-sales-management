package com.sportstore.inventory;

import java.util.List;

import com.sportstore.config.ApiException;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SalespointCatalogSyncService;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Quantity;

@Service
public class InventoryService {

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
        return inventory.findByVariant_Id(variantId).map(Inventory::getQuantity).orElse(0);
    }

    @Transactional(readOnly = true)
    public List<Inventory> getLowStock() {
        return inventory.findLowStock();
    }

    @Transactional
    public void setMinStockThreshold(Long variantId, int threshold) {
        if (threshold < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngưỡng cảnh báo tồn kho không được âm.");
        }
        Inventory record = inventory.findByVariantIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy tồn kho cho biến thể: " + variantId));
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
        Inventory record = getOrCreateInventory(variant);
        record.setQuantity(newStock);
        inventory.save(record);
        synchronizeSalespointStock(variant, newStock);
        variant.setStock(newStock);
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
        Inventory record = getOrCreateInventory(variant);
        if (quantity > Integer.MAX_VALUE - record.getQuantity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng tồn kho vượt giới hạn cho phép.");
        }
        record.setQuantity(record.getQuantity() + quantity);
        inventory.save(record);
        synchronizeSalespointStock(variant, record.getQuantity());
        variant.setStock(record.getQuantity());
        return variant;
    }

    @Transactional
    public ProductVariant deductStock(Long variantId, int quantity, String reason) {
        if (quantity <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng trừ tồn phải lớn hơn 0.");
        }
        ProductVariant variant = variants.findByIdForUpdate(variantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy biến thể với ID: " + variantId));
        Inventory record = getOrCreateInventory(variant);
        if (record.getQuantity() < quantity) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Không đủ tồn kho cho SKU " + variant.getSku() + " (hiện có: " + record.getQuantity() + ").");
        }
        record.setQuantity(record.getQuantity() - quantity);
        inventory.save(record);
        synchronizeSalespointStock(variant, record.getQuantity());
        variant.setStock(record.getQuantity());
        return variant;
    }

    private Inventory getOrCreateInventory(ProductVariant variant) {
        return inventory.findByVariantIdForUpdate(variant.getId())
                .orElseGet(() -> {
                    Inventory record = new Inventory();
                    record.setVariant(variant);
                    record.setQuantity(0);
                    return record;
                });
    }

    private void populateStock(ProductVariant variant) {
        variant.setStock(getStock(variant.getId()));
    }

    private void synchronizeSalespointStock(ProductVariant variant, int quantity) {
        String salespointProductId = variant.getSalespointProductId();
        if (salespointProductId == null || salespointProductId.isBlank()) {
            salespointCatalogSync.synchronize(variant.getProduct(), variant);
            salespointProductId = variant.getSalespointProductId();
        }

        String mappedProductId = salespointProductId;
        UniqueInventoryItem item = salespointInventory
                .findByProductIdentifier(ProductIdentifier.of(mappedProductId))
                .orElseGet(() -> {
                    salespointCatalogSync.synchronize(variant.getProduct(), variant);
                    return salespointInventory
                            .findByProductIdentifier(ProductIdentifier.of(variant.getSalespointProductId()))
                            .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                                    "Không thể khởi tạo mặt hàng tồn kho Salespoint cho SKU " + variant.getSku() + "."));
                });
        long currentQuantity = item.getQuantity().getAmount().longValueExact();
        long difference = quantity - currentQuantity;
        if (difference > 0) {
            item.increaseQuantity(Quantity.of(difference, item.getQuantity().getMetric()));
        } else if (difference < 0) {
            item.decreaseQuantity(Quantity.of(-difference, item.getQuantity().getMetric()));
        }
        salespointInventory.save(item);
    }
}
