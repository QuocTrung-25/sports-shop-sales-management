package com.sportstore.order;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sepay_checkout_sessions")
class SepayCheckoutSession {
    @Id
    @Column(length = 32)
    private String invoice;
    @Column(nullable = false, length = 36)
    private String buyerId;
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount;
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String snapshot;
    @Column(nullable = false)
    private Instant createdAt;

    protected SepayCheckoutSession() {}

    SepayCheckoutSession(String invoice, String buyerId, BigDecimal totalAmount, String snapshot) {
        this.invoice = invoice;
        this.buyerId = buyerId;
        this.totalAmount = totalAmount;
        this.snapshot = snapshot;
        this.createdAt = Instant.now();
    }

    String invoice() { return invoice; }
    String buyerId() { return buyerId; }
    BigDecimal totalAmount() { return totalAmount; }
    String snapshot() { return snapshot; }
}
