package com.sportstore.catalog;

import javax.money.Monetary;
import javax.money.MonetaryAmount;

import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Metric;
import org.salespointframework.quantity.Quantity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalespointCatalogSyncService {

    private final SportCatalog sportCatalog;
    private final UniqueInventory<UniqueInventoryItem> inventory;

    public SalespointCatalogSyncService(
            SportCatalog sportCatalog,
            UniqueInventory<UniqueInventoryItem> inventory) {
        this.sportCatalog = sportCatalog;
        this.inventory = inventory;
    }

    @Transactional
    public void synchronize(SportProduct product, ProductVariant variant) {
        MonetaryAmount price = Monetary.getDefaultAmountFactory()
                .setCurrency("VND")
                .setNumber(variant.salePrice())
                .create();

        String salespointProductId = variant.getSalespointProductId();
        SportCatalogItem item = (salespointProductId == null || salespointProductId.isBlank()
                ? java.util.Optional.<SportCatalogItem>empty()
                : sportCatalog.findById(ProductIdentifier.of(salespointProductId)))
                .or(() -> sportCatalog.findBySkuIgnoreCase(variant.getSku()))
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
        ensureInventoryItem(saved);
    }

    private void ensureInventoryItem(SportCatalogItem product) {
        if (inventory.findByProductIdentifier(product.getId()).isEmpty()) {
            inventory.save(new UniqueInventoryItem(product, Quantity.of(0, Metric.UNIT)));
        }
    }
}
