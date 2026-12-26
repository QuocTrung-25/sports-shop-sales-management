package com.sportstore.catalog;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.sportstore.inventory.InventoryStock;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String sku;
    private String sizeLabel;
    private BigDecimal priceOverride;
    @OneToOne(mappedBy = "variant", cascade = CascadeType.ALL, orphanRemoval = true)
    private InventoryStock inventory;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private SportProduct product;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getSizeLabel() { return sizeLabel; }
    public void setSizeLabel(String sizeLabel) { this.sizeLabel = sizeLabel; }
    public BigDecimal getPriceOverride() { return priceOverride; }
    public void setPriceOverride(BigDecimal priceOverride) { this.priceOverride = priceOverride; }
    public BigDecimal salePrice() { return priceOverride == null ? product.getBasePrice() : priceOverride; }
    public int getStock() { return inventory == null ? 0 : inventory.getQuantity(); }
    public void setStock(int stock) {
        if (inventory == null) inventory = new InventoryStock(this);
        inventory.setQuantity(stock);
    }
    boolean hasInventory() { return inventory != null; }
    public SportProduct getProduct() { return product; }
    public void setProduct(SportProduct product) { this.product = product; }
}
