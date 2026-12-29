package com.sportstore.order;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;

import com.sportstore.catalog.ProductVariant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private PurchaseOrder order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id")
    private ProductVariant variant;
    private int quantity;
    @Column(precision = 15, scale = 2, nullable = false)
    private BigDecimal unitPrice;
    private String productNameSnapshot;
    private String sizeLabelSnapshot;

    protected OrderItem() {}

    OrderItem(PurchaseOrder order, ProductVariant variant, int quantity, BigDecimal unitPrice, String productName,
              String sizeLabel) {
        this.order = order;
        this.variant = variant;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.productNameSnapshot = productName;
        this.sizeLabelSnapshot = sizeLabel;
    }

    boolean matches(Map<String, Integer> quantities) {
        return Integer.valueOf(quantity).equals(quantities.get(variant.getId().toLowerCase(Locale.ROOT)));
    }

    public String getVariantId() { return variant.getId(); }
    public String getProductName() { return productNameSnapshot; }
    String getSizeLabel() { return sizeLabelSnapshot; }
    int getQuantity() { return quantity; }
    BigDecimal getUnitPrice() { return unitPrice; }
}
