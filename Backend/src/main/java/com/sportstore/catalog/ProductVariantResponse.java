package com.sportstore.catalog;

import java.math.BigDecimal;

public record ProductVariantResponse(
        Long id,
        String sku,
        String sizeLabel,
        BigDecimal priceOverride,
        int stock,
        Long productId,
        String productName,
        String productBrand,
        BigDecimal productBasePrice,
        Long productSellerId,
        BigDecimal posPrice,
        BigDecimal onlinePrice) {

    public static ProductVariantResponse from(ProductVariant variant) {
        SportProduct product = variant.getProduct();
        return new ProductVariantResponse(
                variant.getId(),
                variant.getSku(),
                variant.getSizeLabel(),
                variant.getPriceOverride(),
                variant.getStock(),
                product != null ? product.getId() : null,
                product != null ? product.getName() : null,
                product != null ? product.getBrand() : null,
                product != null ? product.getBasePrice() : null,
                product != null ? product.getSellerId() : null,
                variant.salePrice(),
                variant.onlinePrice());
    }
}
