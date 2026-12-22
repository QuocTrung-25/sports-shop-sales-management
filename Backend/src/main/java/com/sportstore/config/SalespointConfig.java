package com.sportstore.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Tích hợp Salespoint Framework 8.0.0 cho Catalog và Inventory trên Spring Boot 3.2.
 * <p>
 * Không dùng @EnableSalespoint trực tiếp vì Salespoint 8.0.0 (built on 3.0.0-M5) tự động
 * import SalespointSecurityConfiguration kế thừa WebSecurityConfigurerAdapter (đã bị gỡ bỏ
 * ở Spring Security 6). Đồng thời giới hạn EntityScan vào catalog/inventory/quantity/support
 * để tránh xung đột bảng ORDERS/USER_ACCOUNT với schema orders/users hiện tại của hệ thống.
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
}
