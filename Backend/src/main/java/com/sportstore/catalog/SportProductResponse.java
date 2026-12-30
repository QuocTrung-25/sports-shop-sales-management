package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.List;

public record SportProductResponse(
        Long id,
        String name,
        String type,
        String sport,
        String brand,
        BigDecimal basePrice,
        String imageUrl,
        String description,
        String salesChannel,
        boolean active,
        Long sellerId,
        long quantitySold,
        List<ProductVariantResponse> variants) {

    public static SportProductResponse from(SportProduct product) {
        return new SportProductResponse(
                product.getId(),
                product.getName(),
                product.getType(),
                product.getSport(),
                product.getBrand(),
                product.getBasePrice(),
                product.getImageUrl(),
                product.getDescription(),
                product.getSalesChannel(),
                product.isActive(),
                product.getSellerId(),
                product.getQuantitySold(),
                product.getVariants().stream().map(ProductVariantResponse::from).toList());
    }
}
