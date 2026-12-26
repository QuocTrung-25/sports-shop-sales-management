package com.sportstore.catalog;

import java.math.BigDecimal;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "sportstore.seed-demo", havingValue = "true")
public class CatalogDataInitializer {

    @Bean
    CommandLineRunner seedCatalog(SportProductRepository products, SportRepository sportRepository,
                                  BrandRepository brandRepository) {
        return args -> {
            if (products.count() > 0) return;

            String[] names = {
                "Giày chạy bộ AirRun", "Áo bóng đá Champion", "Vợt cầu lông Aero",
                "Tạ tay ProGym", "Giày cầu lông Swift", "Bóng đá ProKick",
                "Áo chạy Speed", "Quần gym Flex", "Balo thể thao X",
                "Nón tennis", "Găng tay gym", "Bóng rổ Urban",
                "Bình nước Sport", "Kính bơi Aqua", "Mũ bơi Pro",
                "Dây nhảy Speed", "Thảm yoga", "Bóng chuyền Sea",
                "Áo khoác thể thao", "Giày sneaker Court"
            };
            String[] types = {"SHOES", "CLOTHING", "EQUIPMENT", "EQUIPMENT", "SHOES", "BALL", "CLOTHING", "CLOTHING", "ACCESSORY", "ACCESSORY", "ACCESSORY", "BALL", "ACCESSORY", "ACCESSORY", "ACCESSORY", "EQUIPMENT", "EQUIPMENT", "BALL", "CLOTHING", "SHOES"};
            String[] sports = {"Bóng đá", "Bóng đá", "Cầu lông", "Gym", "Cầu lông", "Bóng đá", "Bóng đá", "Gym", "Tập luyện", "Tennis", "Gym", "Bóng rổ", "Tập luyện", "Bơi", "Bơi", "Gym", "Yoga", "Bóng chuyền", "Tập luyện", "Bóng rổ"};
            String[] brands = {"SportX", "GoalMaster", "AeroPro", "StrongFit", "Swift", "GoalMaster", "SportX", "FlexWear", "PackPro", "TennisX", "StrongFit", "UrbanBall", "Hydro", "AquaX", "AquaX", "JumpFast", "YogaX", "SeaBall", "SportX", "CourtKing"};

            for (int i = 0; i < names.length; i++) {
                SportProduct product = new SportProduct();
                product.setName(names[i]);
                product.setType(types[i]);
                sportRepository.ensureExists(sports[i]);
                product.assignSport(sportRepository.findByNameIgnoreCase(sports[i]).orElseThrow());
                brandRepository.ensureExists(brands[i]);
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
                    variant.setProduct(product);
                    product.getVariants().add(variant);
                }
                products.save(product);
            }
        };
    }
}
