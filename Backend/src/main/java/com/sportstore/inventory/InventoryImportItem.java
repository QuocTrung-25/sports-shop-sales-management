package com.sportstore.inventory;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.sportstore.catalog.ProductVariant;
import org.hibernate.annotations.ColumnDefault;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_import_items")
public class InventoryImportItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "import_id", nullable = false)
    private InventoryImport inventoryImport;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(name = "quantity_added", nullable = false)
    private int quantity;

    @Column(name = "quantity", nullable = false)
    private int legacyQuantity;

    @Column(name = "unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCost;

    @ColumnDefault("0")
    @Column(nullable = false, precision = 15, scale = 2, insertable = false, updatable = false)
    private BigDecimal subtotal;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public InventoryImport getInventoryImport() { return inventoryImport; }
    public void setInventoryImport(InventoryImport inventoryImport) { this.inventoryImport = inventoryImport; }
    public ProductVariant getVariant() { return variant; }
    public void setVariant(ProductVariant variant) { this.variant = variant; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) {
        this.quantity = quantity;
        this.legacyQuantity = quantity;
    }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

    public Long getVariantId() { return variant != null ? variant.getId() : null; }
    public String getSku() { return variant != null ? variant.getSku() : null; }
    public String getSizeLabel() { return variant != null ? variant.getSizeLabel() : null; }
    public String getProductName() { return variant != null ? variant.getProductName() : null; }
    public Integer getNewStock() { return variant != null ? variant.getStock() : null; }
}
