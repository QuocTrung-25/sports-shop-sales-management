package com.sportstore.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.sportstore.catalog.ProductVariant;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class PurchaseOrder {
    @Id
    private String id;
    private String customerId;
    @Column(length = 30)
    private String orderCode;
    @Column(length = 30)
    private String channel;
    private String paymentMethod;
    @Column(length = 30)
    private String status;
    @Column(length = 150)
    private String recipientName;
    @Column(length = 20)
    private String recipientPhone;
    private String shippingAddress;
    private String note;
    @Column(precision = 15, scale = 2)
    private BigDecimal totalAmount;
    @Column(precision = 15, scale = 2)
    private BigDecimal subtotalAmount;
    private Instant createdAt;
    @OneToMany(mappedBy = "order", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private List<OrderItem> items = new ArrayList<>();

    protected PurchaseOrder() {}

    PurchaseOrder(UUID id, String customerId, String recipientName, String recipientPhone,
                  String shippingAddress, String note, String paymentMethod) {
        this.id = id.toString();
        this.customerId = customerId;
        this.orderCode = "ON-" + this.id.replace("-", "").substring(0, 26);
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.shippingAddress = shippingAddress;
        this.note = note;
        this.channel = "ONLINE";
        this.paymentMethod = paymentMethod;
        this.status = "PENDING";
        this.totalAmount = BigDecimal.ZERO;
        this.subtotalAmount = BigDecimal.ZERO;
        this.createdAt = Instant.now();
    }

    void addItem(ProductVariant variant, int quantity, BigDecimal unitPrice) {
        items.add(new OrderItem(this, variant, quantity, unitPrice));
        subtotalAmount = subtotalAmount.add(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        totalAmount = subtotalAmount;
    }

    boolean matches(String customer, String name, String phone, String address, String note,
                    String requestedMethod, Map<String, Integer> quantities) {
        return customer.equals(customerId) && "ONLINE".equals(channel)
                && name.equals(recipientName) && phone.equals(recipientPhone) && address.equals(shippingAddress)
                && Objects.equals(note, this.note) && (requestedMethod == null || requestedMethod.equals(paymentMethod))
                && items.size() == quantities.size()
                && items.stream().allMatch(item -> item.matches(quantities));
    }

    public String getId() { return id; }
    public String getOrderCode() { return orderCode; }
    public String getChannel() { return channel; }
    public String getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    String getRecipientName() { return recipientName; }
    String getRecipientPhone() { return recipientPhone; }
    String getShippingAddress() { return shippingAddress; }
    String getNote() { return note; }
    Instant getCreatedAt() { return createdAt; }
    List<OrderItem> getItems() { return items; }
    String getPaymentMethod() { return paymentMethod; }
    void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    void cancel() { status = "CANCELLED"; }

    String paymentStatus() {
        if ("CANCELLED".equals(status)) return "CANCELLED";
        return "TRANSFER".equals(paymentMethod) ? "SIMULATED" : "PENDING";
    }
}
