package com.sportstore.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderCode,
        String channel,
        Long customerId,
        Long sellerId,
        String recipientName,
        String recipientPhone,
        String recipientEmail,
        String shippingAddress,
        String note,
        String paymentMethod,
        String paymentStatus,
        String status,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<OrderItemResponse> items) {

    public record OrderItemResponse(
            Long variantId,
            String productName,
            String sku,
            String sizeLabel,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal basePriceSnapshot,
            BigDecimal lineTotal,
            String imageUrl) {
    }
}
