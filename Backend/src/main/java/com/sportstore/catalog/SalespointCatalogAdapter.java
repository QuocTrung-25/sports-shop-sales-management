package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.Optional;

import javax.money.Monetary;

import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Metric;
import org.salespointframework.quantity.Quantity;
import org.springframework.stereotype.Component;

/** Keeps Salespoint's per-SKU catalog as a projection of the shared sport product model. */
@Component
public class SalespointCatalogAdapter {

    private static final String CURRENCY = "VND";

    private final SportCatalog catalog;
    private final UniqueInventory<UniqueInventoryItem> inventory;

    public SalespointCatalogAdapter(
            SportCatalog catalog,
            UniqueInventory<UniqueInventoryItem> inventory) {
        this.catalog = catalog;
        this.inventory = inventory;
    }

    public void synchronize(ProductVariant variant) {
        SportProduct product = variant.getProduct();
        BigDecimal price = variant.getPriceOverride() != null
                ? variant.getPriceOverride()
                : product.getBasePrice();

        SportCatalogItem item = findMappedItem(variant)
                .orElseGet(() -> new SportCatalogItem(
                        product.getName(), amount(price), variant.getSku(), variant.getSizeLabel(),
                        product.getType(), product.getSport(), product.getBrand()));

        item.setName(product.getName());
        item.setPrice(amount(price));
        item.setSku(variant.getSku());
        item.setSizeLabel(variant.getSizeLabel());
        item.syncCategories(product.getType(), product.getSport(), product.getBrand());

        SportCatalogItem saved = catalog.save(item);
        variant.setSalespointProductId(saved.getId().toString());
        ensureInventoryItem(saved);
    }

    public void synchronizeStock(ProductVariant variant, int quantity) {
        if (quantity < 0) throw new IllegalArgumentException("Inventory quantity cannot be negative");
        synchronize(variant);

        ProductIdentifier productId = ProductIdentifier.of(variant.getSalespointProductId());
        UniqueInventoryItem item = inventory.findByProductIdentifier(productId)
                .orElseThrow(() -> new IllegalStateException(
                        "Could not create Salespoint inventory projection for SKU " + variant.getSku()));
        long currentQuantity = item.getQuantity().getAmount().longValueExact();
        long difference = quantity - currentQuantity;
        if (difference > 0) {
            item.increaseQuantity(Quantity.of(difference, item.getQuantity().getMetric()));
        } else if (difference < 0) {
            item.decreaseQuantity(Quantity.of(-difference, item.getQuantity().getMetric()));
        }
        inventory.save(item);
    }

    public void remove(ProductVariant variant) {
        findMappedItem(variant).ifPresent(item -> {
            inventory.findByProductIdentifier(item.getId()).ifPresent(inventory::delete);
            catalog.delete(item);
        });
        variant.setSalespointProductId(null);
    }

    private Optional<SportCatalogItem> findMappedItem(ProductVariant variant) {
        if (variant.getSalespointProductId() != null && !variant.getSalespointProductId().isBlank()) {
            Optional<SportCatalogItem> byId = catalog.findById(
                    ProductIdentifier.of(variant.getSalespointProductId()));
            if (byId.isPresent()) return byId;
        }
        return catalog.findBySkuIgnoreCase(variant.getSku());
    }

    private void ensureInventoryItem(SportCatalogItem product) {
        if (inventory.findByProductIdentifier(product.getId()).isEmpty()) {
            inventory.save(new UniqueInventoryItem(product, Quantity.of(0, Metric.UNIT)));
        }
    }

    private javax.money.MonetaryAmount amount(BigDecimal value) {
        return Monetary.getDefaultAmountFactory()
                .setCurrency(CURRENCY)
                .setNumber(value)
                .create();
    }
}
