package com.sportstore.order;

import java.math.BigDecimal;
import java.util.List;

public record PosOrderRequest(
        Long customerId,
        List<PosOrderItemRequest> items,
        BigDecimal discountAmount,
        String paymentMethod,
        boolean paymentConfirmed) {
}
