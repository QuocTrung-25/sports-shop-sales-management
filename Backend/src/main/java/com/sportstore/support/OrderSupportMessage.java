package com.sportstore.support;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_support_messages")
public class OrderSupportMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String orderId;

    private String senderId;

    @Column(nullable = false)
    private boolean fromStaff;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(nullable = false)
    private Instant createdAt;

    protected OrderSupportMessage() {}

    OrderSupportMessage(String orderId, String senderId, boolean fromStaff, String content) {
        this.orderId = orderId;
        this.senderId = senderId;
        this.fromStaff = fromStaff;
        this.content = content;
        this.createdAt = Instant.now();
    }

    Long getId() { return id; }
    boolean isFromStaff() { return fromStaff; }
    String getContent() { return content; }
    Instant getCreatedAt() { return createdAt; }
}
