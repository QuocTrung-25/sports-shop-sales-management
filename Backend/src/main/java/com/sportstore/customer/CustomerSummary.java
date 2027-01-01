package com.sportstore.customer;

import java.math.BigDecimal;

public record CustomerSummary(
        Long id,
        String name,
        String phone,
        String address,
        String tier,
        BigDecimal totalSpent,
        Long userId) {

    public static CustomerSummary from(Customer customer) {
        return from(customer, customer.getTotalSpent());
    }

    public static CustomerSummary from(Customer customer, BigDecimal totalSpent) {
        return new CustomerSummary(
                customer.getId(),
                customer.getFullName(),
                customer.getPhone(),
                customer.getAddress(),
                customer.getTier(),
                totalSpent,
                customer.getUserId());
    }
}
