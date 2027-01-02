package com.sportstore.catalog;

import javax.money.Monetary;
import javax.money.MonetaryAmount;

import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Metric;
import org.salespointframework.quantity.Quantity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalespointCatalogSyncService {

    private final SportCatalog sportCatalog;
    private final UniqueInventory<UniqueInventoryItem> inventory;
    private final JdbcTemplate jdbcTemplate;

    public SalespointCatalogSyncService(
            SportCatalog sportCatalog,
            UniqueInventory<UniqueInventoryItem> inventory,
            JdbcTemplate jdbcTemplate) {
        this.sportCatalog = sportCatalog;
        this.inventory = inventory;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void synchronize(SportProduct product, ProductVariant variant, int initialStock) {
        if (initialStock < 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Tồn kho khởi tạo không hợp lệ cho SKU " + variant.getSku() + ".");
        }
        MonetaryAmount price = Monetary.getDefaultAmountFactory()
                .setCurrency("VND")
                .setNumber(variant.salePrice())
                .create();

        java.util.Optional<SportCatalogItem> existingItem =
                findOrUpgradeLegacyItem(variant.getSalespointProductId(), variant.getSku());
        boolean newCatalogItem = existingItem.isEmpty();
        SportCatalogItem item = existingItem
                .orElseGet(() -> new SportCatalogItem(
                        product.getName(), price, variant.getSku(), variant.getSizeLabel(),
                        product.getType(), product.getSport(), product.getBrand()));
        item.setName(product.getName());
        item.setPrice(price);
        item.setSku(variant.getSku());
        item.setSizeLabel(variant.getSizeLabel());
        item.syncCategories(product.getType(), product.getSport(), product.getBrand());
        SportCatalogItem saved = sportCatalog.save(item);
        variant.setSalespointProductId(saved.getId().toString());
        ensureInventoryItem(saved, initialStock, newCatalogItem);
    }

    @Transactional
    public void remove(ProductVariant variant) {
        findOrUpgradeLegacyItem(variant.getSalespointProductId(), variant.getSku()).ifPresent(item -> {
            inventory.findByProductIdentifier(item.getId()).ifPresent(inventory::delete);
            sportCatalog.delete(item);
        });
    }

    private java.util.Optional<SportCatalogItem> findOrUpgradeLegacyItem(String productId, String sku) {
        if (productId != null && !productId.isBlank()) {
            ProductIdentifier identifier = ProductIdentifier.of(productId);
            jdbcTemplate.update(
                    "UPDATE product SET dtype = 'SportCatalogItem' WHERE product_id = ? AND dtype = 'Product'",
                    productId);
            java.util.Optional<SportCatalogItem> item = sportCatalog.findById(identifier);
            if (item.isPresent()) return item;
        }

        java.util.Optional<SportCatalogItem> item = sportCatalog.findBySkuIgnoreCase(sku);
        if (item.isPresent()) return item;

        jdbcTemplate.update(
                "UPDATE product SET dtype = 'SportCatalogItem' WHERE sku = ? AND dtype = 'Product'",
                sku);
        return sportCatalog.findBySkuIgnoreCase(sku);
    }

    private void ensureInventoryItem(SportCatalogItem product, int initialStock, boolean newCatalogItem) {
        if (inventory.findByProductIdentifier(product.getId()).isEmpty()) {
            if (!newCatalogItem) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Thiếu tồn kho Salespoint cho SKU " + product.getSku()
                                + "; hãy chạy migration Catalog/Inventory trước khi tiếp tục.");
            }
            inventory.save(new UniqueInventoryItem(product, Quantity.of(initialStock, Metric.UNIT)));
        }
    }
}
