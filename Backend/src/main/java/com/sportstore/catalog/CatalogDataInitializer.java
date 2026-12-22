package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.javamoney.moneta.Money;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.salespointframework.quantity.Quantity;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class CatalogDataInitializer {

    @PersistenceContext
    private EntityManager entityManager;

    @Bean
    CommandLineRunner seedCatalog(SportProductRepository products,
                                  ProductVariantRepository variants,
                                  CatalogService catalogService,
                                  SportCatalog sportCatalog,
                                  UniqueInventory<UniqueInventoryItem> uniqueInventory,
                                  TransactionTemplate txTemplate) {
        return args -> {
            if (products.count() == 0) {
                String[] names = {
                    "Giày chạy bộ AirRun", "Áo bóng đá Champion", "Vợt cầu lông Aero",
                    "Tạ tay ProGym", "Giày cầu lông Swift", "Bóng đá ProKick",
                    "Áo chạy Speed", "Quần gym Flex", "Balo thể thao X",
                    "Nón tennis", "Găng tay gym", "Bóng rổ Urban",
                    "Bình nước Sport", "Kính bơi Aqua", "Mũ bơi Pro",
                    "Dây nhảy Speed", "Thảm yoga", "Bóng chuyền Sea",
                    "Áo khoác thể thao", "Giày sneaker Court"
                };
                String[] types = {"Giày", "Áo", "Vợt", "Dụng cụ", "Giày", "Bóng", "Áo", "Quần", "Phụ kiện", "Phụ kiện", "Phụ kiện", "Bóng", "Phụ kiện", "Phụ kiện", "Phụ kiện", "Dụng cụ", "Dụng cụ", "Bóng", "Áo", "Giày"};
                String[] sports = {"Chạy bộ", "Bóng đá", "Cầu lông", "Gym", "Cầu lông", "Bóng đá", "Chạy bộ", "Gym", "Tập luyện", "Tennis", "Gym", "Bóng rổ", "Tập luyện", "Bơi", "Bơi", "Gym", "Yoga", "Bóng chuyền", "Tập luyện", "Bóng rổ"};
                String[] brands = {"SportX", "GoalMaster", "AeroPro", "StrongFit", "Swift", "GoalMaster", "SportX", "FlexWear", "PackPro", "TennisX", "StrongFit", "UrbanBall", "Hydro", "AquaX", "AquaX", "JumpFast", "YogaX", "SeaBall", "SportX", "CourtKing"};

                for (int i = 0; i < names.length; i++) {
                    SportProduct product = new SportProduct();
                    product.setName(names[i]);
                    product.setType(types[i]);
                    product.setSport(sports[i]);
                    product.setBrand(brands[i]);
                    product.setDescription("Sản phẩm " + names[i] + " chất lượng, phù hợp cho luyện tập và thi đấu.");
                    product.setBasePrice(BigDecimal.valueOf(350000L + i * 75000L));
                    product.setImageUrl("https://placehold.co/600x600?text=" + (i + 1));
                    product.setActive(true);

                    String[] sizes = i % 3 == 0 ? new String[]{"S", "M", "L"} : i % 2 == 0 ? new String[]{"39", "40", "41"} : new String[]{"S", "M"};
                    for (int v = 0; v < sizes.length; v++) {
                        ProductVariant variant = new ProductVariant();
                        variant.setSku("SP-" + (i + 1) + "-" + sizes[v]);
                        variant.setSizeLabel(sizes[v]);
                        variant.setPriceOverride(product.getBasePrice());
                        variant.setStock(8 + v * 4);
                        product.getVariants().add(variant);
                    }
                    catalogService.createProduct(product);
                }
                return;
            }

            // Đồng bộ dữ liệu biến thể cũ (nếu DB đã có dữ liệu trước khi tích hợp Salespoint)
            txTemplate.executeWithoutResult(status -> {
                List<ProductVariant> unlinked = variants.findAll().stream()
                        .filter(v -> v.getSalespointProductId() == null || v.getSalespointProductId().isBlank())
                        .toList();
                for (ProductVariant variant : unlinked) {
                    int legacyStock = readLegacyStockColumn(variant.getId());
                    SportProduct p = variant.getProduct();
                    BigDecimal effectivePrice = variant.getPriceOverride() != null
                            ? variant.getPriceOverride()
                            : (p != null && p.getBasePrice() != null ? p.getBasePrice() : BigDecimal.ZERO);

                    SportCatalogItem item = sportCatalog.findBySkuIgnoreCase(variant.getSku())
                            .orElseGet(() -> sportCatalog.save(new SportCatalogItem(
                                    (p != null ? p.getName() : "Product") + " - " + variant.getSizeLabel(),
                                    Money.of(effectivePrice, "VND"),
                                    variant.getSku(),
                                    variant.getSizeLabel(),
                                    p != null ? p.getType() : null,
                                    p != null ? p.getSport() : null,
                                    p != null ? p.getBrand() : null
                            )));

                    if (uniqueInventory.findByProductIdentifier(item.getId()).isEmpty()) {
                        uniqueInventory.save(new UniqueInventoryItem(item, Quantity.of(Math.max(0, legacyStock))));
                    }
                    variant.setSalespointProductId(item.getId().toString());
                    variants.save(variant);
                }
            });
        };
    }

    private int readLegacyStockColumn(Long variantId) {
        try {
            Object val = entityManager
                    .createNativeQuery("SELECT stock FROM product_variants WHERE id = :id")
                    .setParameter("id", variantId)
                    .getSingleResult();
            return val instanceof Number n ? n.intValue() : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }
}
