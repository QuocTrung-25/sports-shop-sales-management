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
 * Registers Salespoint Catalog entities and repositories used by the variant projection.
 * The application retains its own JWT security, account, inventory and order models.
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
     * Repairs legacy Salespoint product/inventory rows (missing VND currency prefix or non-UNIT metric)
     * so Hibernate's MonetaryAmountAttributeConverter and Salespoint Quantity checks never fail.
     */
    @Bean
    @Order(1)
    CommandLineRunner repairLegacySalespointData(JdbcTemplate jdbcTemplate) {
        return args -> {
            try {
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
            } catch (Exception ex) {
                log.debug("Skipped legacy Salespoint SQL repair during startup: {}", ex.getMessage());
            }
        };
    }
}
