package com.sportstore.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderCode,
        OrderChannel channel,
        Long customerId,
        Long sellerId,
        String recipientName,
        String recipientPhone,
        String recipientEmail,
        String shippingAddress,
        String note,
        PaymentMethod paymentMethod,
        OrderPaymentStatus paymentStatus,
        OrderStatus status,
        Long paymentConfirmedBy,
        LocalDateTime paymentConfirmedAt,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<OrderItemResponse> items) {

    public record OrderItemResponse(
            Long variantId,
            String productName,
            String sizeLabel,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            String imageUrl) {
    }
}
