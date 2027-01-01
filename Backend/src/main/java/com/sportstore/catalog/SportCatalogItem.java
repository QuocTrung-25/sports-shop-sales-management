package com.sportstore.catalog;

import javax.money.MonetaryAmount;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import org.salespointframework.catalog.Product;
import org.salespointframework.quantity.Metric;

@Entity
public class SportCatalogItem extends Product {

    @Column(unique = true, length = 100)
    private String sku;

    @Column(name = "size_label", length = 30)
    private String sizeLabel;

    @Column(length = 100)
    private String brand;

    @Column(length = 100)
    private String sport;

    @Column(name = "product_type", length = 100)
    private String productType;

    protected SportCatalogItem() {
    }

    public SportCatalogItem(String name, MonetaryAmount price, String sku, String sizeLabel,
                            String productType, String sport, String brand) {
        super(name, price, Metric.UNIT);
        this.sku = sku;
        this.sizeLabel = sizeLabel;
        this.productType = productType;
        this.sport = sport;
        this.brand = brand;
        syncCategories(productType, sport, brand);
    }

    public void syncCategories(String productType, String sport, String brand) {
        this.productType = productType;
        this.sport = sport;
        this.brand = brand;
        getCategories().toList().forEach(this::removeCategory);
        if (productType != null && !productType.isBlank()) addCategory(productType.trim());
        if (sport != null && !sport.isBlank()) addCategory(sport.trim());
        if (brand != null && !brand.isBlank()) addCategory(brand.trim());
    }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getSizeLabel() { return sizeLabel; }
    public void setSizeLabel(String sizeLabel) { this.sizeLabel = sizeLabel; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getSport() { return sport; }
    public void setSport(String sport) { this.sport = sport; }
    public String getProductType() { return productType; }
    public void setProductType(String productType) { this.productType = productType; }
}
