package com.sportstore.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

@Entity
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String sku;

    @Column(name = "size_label", nullable = false, length = 30)
    private String sizeLabel;

    private BigDecimal priceOverride;

    @Column(name = "salespoint_product_id", nullable = false, unique = true, length = 64)
    private String salespointProductId;

    /** Tồn kho được điền từ Salespoint khi trả dữ liệu API. */
    @Transient
    private int stock;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private SportProduct product;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getSizeLabel() { return sizeLabel; }
    public void setSizeLabel(String sizeLabel) { this.sizeLabel = sizeLabel; }
    public BigDecimal salePrice() {
        BigDecimal basePrice = product != null ? product.getBasePrice() : null;
        if (basePrice == null) return null;
        if (product.getSellerId() == null) return applyMarkup(basePrice, "1.02");
        return priceOverride == null ? basePrice : priceOverride;
    }
    public BigDecimal onlinePrice() {
        BigDecimal price = salePrice();
        return price == null || product.getSellerId() == null ? price : applyMarkup(price, "1.05");
    }
    private static BigDecimal applyMarkup(BigDecimal price, String multiplier) {
        return price.multiply(new BigDecimal(multiplier)).setScale(2, RoundingMode.HALF_UP);
    }
    public BigDecimal getPriceOverride() { return priceOverride; }
    public void setPriceOverride(BigDecimal priceOverride) { this.priceOverride = priceOverride; }
    public String getSalespointProductId() { return salespointProductId; }
    public void setSalespointProductId(String salespointProductId) { this.salespointProductId = salespointProductId; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
    public SportProduct getProduct() { return product; }
    public void setProduct(SportProduct product) { this.product = product; }

    public Long getProductId() { return product != null ? product.getId() : null; }
    public String getProductName() { return product != null ? product.getName() : null; }
    public String getProductBrand() { return product != null ? product.getBrand() : null; }
    public BigDecimal getProductBasePrice() { return product != null ? product.getBasePrice() : null; }
}
