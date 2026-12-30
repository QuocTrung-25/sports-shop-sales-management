package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

@Entity
@Table(name = "products")
public class SportProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Column(name = "category", nullable = false)
    private String type;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sport_id", nullable = false)
    @JsonIgnore
    private Sport sportRecord;
    @Transient
    private String sport;
    @Column(nullable = false, length = 100)
    private String brand;
    @Column(name = "image_url", length = 500)
    private String imageUrl;
    private String description;
    private BigDecimal basePrice;
    @Column(name = "sales_channel", nullable = false, length = 10)
    private String salesChannel = "BOTH";
    @Column(name = "is_active", nullable = false)
    private boolean active = true;
    @Column(name = "seller_id")
    private Long sellerId;
    @Transient
    private long quantitySold;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ProductVariant> variants = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getSport() { return sportRecord != null ? sportRecord.getName() : sport; }
    public void setSport(String sport) { this.sport = sport; }
    @JsonIgnore
    public Sport getSportRecord() { return sportRecord; }
    public void setSportRecord(Sport sportRecord) { this.sportRecord = sportRecord; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getBasePrice() { return basePrice; }
    public void setBasePrice(BigDecimal basePrice) { this.basePrice = basePrice; }
    public String getSalesChannel() { return salesChannel; }
    public void setSalesChannel(String salesChannel) { this.salesChannel = salesChannel; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public long getQuantitySold() { return quantitySold; }
    public void setQuantitySold(long quantitySold) { this.quantitySold = quantitySold; }
    public List<ProductVariant> getVariants() { return variants; }
    public void setVariants(List<ProductVariant> variants) { this.variants = variants; }
}
