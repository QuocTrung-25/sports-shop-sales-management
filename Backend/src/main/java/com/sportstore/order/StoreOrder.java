package com.sportstore.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;

@Entity(name = "StoreOrder")
@Table(name = "orders")
public class StoreOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_code", nullable = false, unique = true, length = 30)
    private String orderCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrderChannel channel;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "seller_id")
    private Long sellerId;

    @Column(name = "recipient_name", nullable = false, length = 150)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false, length = 20)
    private String recipientPhone;

    @Column(name = "recipient_email", length = 150)
    private String recipientEmail;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'UNPAID'")
    @Column(name = "payment_status", nullable = false, length = 16)
    private OrderPaymentStatus paymentStatus = OrderPaymentStatus.UNPAID;

    @Column(name = "payment_confirmed_by")
    private Long paymentConfirmedBy;

    @Column(name = "payment_confirmed_at")
    private LocalDateTime paymentConfirmedAt;

    @ColumnDefault("false")
    @Column(name = "stock_deducted_at_checkout", nullable = false)
    private boolean stockDeductedAtCheckout;

    @Column(name = "sepay_invoice", length = 32, unique = true)
    private String sepayInvoice;

    @Column(name = "sepay_transaction_id", length = 80, unique = true)
    private String sepayTransactionId;

    @Column(name = "shipping_address", columnDefinition = "text")
    private String shippingAddress;

    @Column(columnDefinition = "text")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "subtotal_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotalAmount = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<StoreOrderItem> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderCode() { return orderCode; }
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }
    public OrderChannel getChannel() { return channel; }
    public void setChannel(OrderChannel channel) { this.channel = channel; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getRecipientPhone() { return recipientPhone; }
    public void setRecipientPhone(String recipientPhone) { this.recipientPhone = recipientPhone; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public void setSubtotalAmount(BigDecimal subtotalAmount) { this.subtotalAmount = subtotalAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<StoreOrderItem> getItems() { return items; }
    public void setItems(List<StoreOrderItem> items) { this.items = items; }

    public void addItem(StoreOrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }
    public OrderPaymentStatus paymentStatus() { return paymentStatus; }
    public Long getPaymentConfirmedBy() { return paymentConfirmedBy; }
    public LocalDateTime getPaymentConfirmedAt() { return paymentConfirmedAt; }
    boolean paid() { return paymentStatus == OrderPaymentStatus.PAID; }
    boolean hasPendingPayment() { return sepayInvoice != null && !paid(); }
    void markPaidByStaff(Long staffId) {
        paymentStatus = OrderPaymentStatus.PAID;
        paymentConfirmedBy = staffId;
        paymentConfirmedAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    void markPaidBySepay(String transactionId) {
        if (!paid()) {
            paymentStatus = OrderPaymentStatus.PAID;
            paymentConfirmedBy = null;
            paymentConfirmedAt = LocalDateTime.now();
            updatedAt = paymentConfirmedAt;
        }
        sepayTransactionId = transactionId;
    }
    boolean wasStockDeductedAtCheckout() { return stockDeductedAtCheckout; }
    void markStockDeductedAtCheckout() { stockDeductedAtCheckout = true; }
    String sepayInvoice() { return sepayInvoice; }
    void setSepayInvoice(String invoice) { sepayInvoice = invoice; }
}
