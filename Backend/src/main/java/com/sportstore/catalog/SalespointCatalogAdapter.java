package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.Optional;

import javax.money.Monetary;

import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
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
        if (inventory.findByProductIdentifier(saved.getId()).isEmpty()) {
            inventory.save(new UniqueInventoryItem(saved, org.salespointframework.quantity.Quantity.of(
                    0, org.salespointframework.quantity.Metric.UNIT)));
        }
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

    private javax.money.MonetaryAmount amount(BigDecimal value) {
        return Monetary.getDefaultAmountFactory()
                .setCurrency(CURRENCY)
                .setNumber(value)
                .create();
    }
}
