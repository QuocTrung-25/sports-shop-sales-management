package com.sportstore.cart;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.sportstore.catalog.ProductVariant;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "carts")
public class Cart {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String userId;
    private Instant updatedAt;
    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {}

    Cart(String userId) {
        this.userId = userId;
        touch();
    }

    String getId() { return id; }
    List<CartItem> getItems() { return items; }

    void add(ProductVariant variant, int quantity) {
        items.add(new CartItem(this, variant, quantity));
    }

    void touch() {
        updatedAt = Instant.now();
    }
}
