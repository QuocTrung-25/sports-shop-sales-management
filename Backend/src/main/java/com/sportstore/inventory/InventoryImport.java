package com.sportstore.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.sportstore.user.UserAccount;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

@Entity
@Table(name = "inventory_imports")
public class InventoryImport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "import_code", nullable = false, unique = true, length = 30)
    private String importCode;

    @Column(name = "supplier_name", nullable = false, length = 200)
    private String supplierName;

    @Column(name = "supplier", nullable = false, length = 200)
    private String legacySupplier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    @JsonIgnore
    private InventorySupplier supplierRecord;

    @Column(name = "created_by", nullable = false)
    private Long createdById;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by", insertable = false, updatable = false)
    @JsonIgnore
    private UserAccount creator;

    @Transient
    private String createdByName;

    @Column(name = "total_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCost = BigDecimal.ZERO;

    @Column(columnDefinition = "text")
    private String note;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "imported_at", insertable = false, updatable = false)
    private Instant importedAt;

    @OneToMany(mappedBy = "inventoryImport", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<InventoryImportItem> items = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getImportCode() { return importCode; }
    public void setImportCode(String importCode) { this.importCode = importCode; }
    public String getSupplier() { return supplierName; }
    public void setSupplier(String supplier) {
        this.supplierName = supplier;
        this.legacySupplier = supplier;
    }
    public Long getSupplierId() { return supplierRecord != null ? supplierRecord.getId() : null; }
    public void setSupplierRecord(InventorySupplier supplierRecord) { this.supplierRecord = supplierRecord; }
    public String getCreatedBy() {
        if (createdByName != null) return createdByName;
        return creator != null ? creator.getUsername() : null;
    }
    public void setCreatedById(Long createdById) { this.createdById = createdById; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }
    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public Instant getCreatedAt() { return createdAt != null ? createdAt : importedAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public List<InventoryImportItem> getItems() { return items; }
    public void setItems(List<InventoryImportItem> items) { this.items = items; }
}
