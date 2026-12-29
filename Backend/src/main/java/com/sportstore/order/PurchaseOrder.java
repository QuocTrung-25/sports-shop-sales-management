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
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "orders")
public class PurchaseOrder {
    @Id
    private String id;
    private String customerId;
    private String sellerId;
    @Column(length = 30)
    private String orderCode;
    @Column(length = 30)
    private String channel;
    private String paymentMethod;
    @ColumnDefault("'UNPAID'")
    @Column(nullable = false, length = 16)
    private String paymentStatus = "UNPAID";
    @Column(length = 32, unique = true)
    private String sepayInvoice;
    @Column(length = 80, unique = true)
    private String sepayTransactionId;
    @Column(length = 30)
    private String status;
    @ColumnDefault("false")
    @Column(name = "stock_deducted_at_checkout", nullable = false)
    private boolean stockDeductedAtCheckout;
    @Column(length = 150)
    private String recipientName;
    @Column(length = 20)
    private String recipientPhone;
    @Column(length = 150)
    private String recipientEmail;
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

    PurchaseOrder(UUID id, String customerId, String recipientName, String recipientPhone, String recipientEmail,
                  String shippingAddress, String note, String paymentMethod) {
        this.id = id.toString();
        this.customerId = customerId;
        this.orderCode = "ON-" + this.id.replace("-", "").substring(0, 26);
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.recipientEmail = recipientEmail;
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
        addItem(variant, quantity, unitPrice, variant.getProduct().getName(), variant.getSizeLabel());
    }

    void addItem(ProductVariant variant, int quantity, BigDecimal unitPrice, String productName, String sizeLabel) {
        items.add(new OrderItem(this, variant, quantity, unitPrice, productName, sizeLabel));
        subtotalAmount = subtotalAmount.add(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        totalAmount = subtotalAmount;
    }

    boolean matches(String customer, String name, String phone, String email, String address, String note,
                    String requestedMethod, Map<String, Integer> quantities) {
        return customer.equals(customerId) && "ONLINE".equals(channel)
                && name.equals(recipientName) && phone.equals(recipientPhone) && address.equals(shippingAddress)
                && (email == null || email.equals(recipientEmail))
                && Objects.equals(note, this.note) && (requestedMethod == null || requestedMethod.equals(paymentMethod))
                && items.size() == quantities.size()
                && items.stream().allMatch(item -> item.matches(quantities));
    }

    public String getId() { return id; }
    public String getOrderCode() { return orderCode; }
    public String getChannel() { return channel; }
    public String getStatus() { return status; }
    boolean wasStockDeductedAtCheckout() { return stockDeductedAtCheckout; }
    void markStockDeductedAtCheckout() { stockDeductedAtCheckout = true; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    String getRecipientName() { return recipientName; }
    String getRecipientPhone() { return recipientPhone; }
    String getRecipientEmail() { return recipientEmail; }
    String getShippingAddress() { return shippingAddress; }
    String getNote() { return note; }
    Instant getCreatedAt() { return createdAt; }
    public List<OrderItem> getItems() { return items; }
    String getPaymentMethod() { return paymentMethod; }
    void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    void cancel() { status = "CANCELLED"; }
    void confirm(String seller) { status = "CONFIRMED"; sellerId = seller; }
    void complete(String seller) { status = "COMPLETED"; sellerId = seller; }

    public String paymentStatus() { return paymentStatus; }
    boolean paid() { return "PAID".equals(paymentStatus); }
    boolean hasPendingPayment() { return sepayInvoice != null && !paid(); }
    void markPaid() { paymentStatus = "PAID"; }

    String sepayInvoice() { return sepayInvoice; }
    void setSepayInvoice(String invoice) { sepayInvoice = invoice; }

    void markPaidBySepay(String transactionId) {
        markPaid();
        sepayTransactionId = transactionId;
    }

    void requireNoPaymentToCancelOrChange() {
        if (paid() || hasPendingPayment()) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "Đơn đã thanh toán hoặc đang chờ kết quả từ cổng thanh toán.");
        }
    }
}
