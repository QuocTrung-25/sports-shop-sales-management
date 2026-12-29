package com.sportstore.review;

import java.time.Instant;

import com.sportstore.user.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "product_reviews", uniqueConstraints =
        @UniqueConstraint(name = "uk_review_order_product", columnNames = {"order_id", "product_id"}))
public class ProductReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String orderId;
    @Column(nullable = false)
    private String productId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private UserAccount reviewer;
    @Column(nullable = false)
    private int rating;
    @Column(length = 1000)
    private String comment;
    @Column(nullable = false)
    private Instant createdAt;

    protected ProductReview() {}

    ProductReview(String orderId, String productId, UserAccount reviewer, int rating, String comment) {
        this.orderId = orderId;
        this.productId = productId;
        this.reviewer = reviewer;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = Instant.now();
    }

    Long getId() { return id; }
    String getProductId() { return productId; }
    String getUsername() { return reviewer.getUsername(); }
    int getRating() { return rating; }
    String getComment() { return comment; }
    Instant getCreatedAt() { return createdAt; }
}
