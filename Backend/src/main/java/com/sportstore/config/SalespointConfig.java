package com.sportstore.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.core.annotation.Order;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Registers the Salespoint Catalog and Inventory entities used by the store.
 * Application accounts, orders, stock thresholds and JWT security remain application-owned.
 * Salespoint 8.0.0's broad security configuration is intentionally not imported because it
 * extends WebSecurityConfigurerAdapter, which is absent from the Spring Security 6 line here.
 */
@Configuration
@EntityScan(basePackages = {
        "com.sportstore",
        "org.salespointframework.catalog",
        "org.salespointframework.inventory",
        "org.salespointframework.quantity",
        "org.salespointframework.support"
})
@EnableJpaRepositories(basePackages = {
        "com.sportstore",
        "org.salespointframework.catalog",
        "org.salespointframework.inventory"
})
@ComponentScan(
        basePackages = "org.salespointframework.inventory",
        useDefaultFilters = false,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "org\\.salespointframework\\.inventory\\.InventoryItemCreationListener"
        )
)
public class SalespointConfig {

    private static final Logger log = LoggerFactory.getLogger(SalespointConfig.class);

    /**
     * Repairs legacy Salespoint product/inventory rows before validating their mappings.
     */
    @Bean
    @Order(1)
    CommandLineRunner repairLegacySalespointData(JdbcTemplate jdbcTemplate) {
        return args -> {
            int fixedDtype = jdbcTemplate.update(
                    "UPDATE product SET dtype = 'SportCatalogItem' WHERE dtype = 'Product'");
            int fixedMetric = jdbcTemplate.update(
                    "UPDATE product SET metric = 4 WHERE metric IS NULL OR metric <> 4");
            int fixedPrice = jdbcTemplate.update(
                    "UPDATE product SET price = CONCAT('VND ', TRIM(price)) "
                            + "WHERE price IS NOT NULL AND TRIM(price) <> '' AND price NOT LIKE 'VND %'");
            int fixedItemMetric = jdbcTemplate.update(
                    "UPDATE unique_inventory_item SET quantity_metric = 4 "
                            + "WHERE quantity_metric IS NULL OR quantity_metric <> 4");
            if (fixedDtype + fixedMetric + fixedPrice + fixedItemMetric > 0) {
                log.info("Repaired legacy Salespoint rows: dtype={}, metric={}, price={}, inventoryMetric={}",
                        fixedDtype, fixedMetric, fixedPrice, fixedItemMetric);
            }
        };
    }

    @Bean
    @Order(2)
    CommandLineRunner validateSalespointCatalogInventory(JdbcTemplate jdbcTemplate) {
        return args -> {
            Long invalidMappings = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*)
                    FROM product_variants v
                    LEFT JOIN product p ON p.product_id = v.salespoint_product_id
                    LEFT JOIN unique_inventory_item i ON i.product_product_id = p.product_id
                    WHERE v.salespoint_product_id IS NULL
                       OR TRIM(v.salespoint_product_id) = ''
                       OR p.product_id IS NULL
                       OR p.dtype IS NULL
                       OR p.dtype <> 'SportCatalogItem'
                       OR p.sku IS NULL
                       OR p.sku <> v.sku
                       OR i.inventory_item_id IS NULL
                       OR i.quantity_amount IS NULL
                       OR i.quantity_metric IS NULL
                       OR i.quantity_metric <> 4
                       OR i.quantity_amount < 0
                       OR i.quantity_amount > 2147483647
                       OR i.quantity_amount <> FLOOR(i.quantity_amount)
                    """, Long.class);
            if (invalidMappings != null && invalidMappings > 0) {
                throw new IllegalStateException("Found " + invalidMappings
                        + " product variants without a valid Salespoint Catalog/Inventory mapping. "
                        + "Run database/migrate_salespoint_catalog_inventory.sql before starting the backend.");
            }
            Long productsWithoutVariants = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*)
                    FROM products p
                    WHERE NOT EXISTS (
                        SELECT 1 FROM product_variants v WHERE v.product_id = p.id
                    )
                    """, Long.class);
            if (productsWithoutVariants != null && productsWithoutVariants > 0) {
                throw new IllegalStateException("Found " + productsWithoutVariants
                        + " products without a variant; every product needs a Salespoint Catalog item.");
            }
        };
    }
}
