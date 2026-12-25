package com.sportstore.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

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
        "org.salespointframework.quantity",
        "org.salespointframework.support"
})
@EnableJpaRepositories(basePackages = {
        "com.sportstore",
        "org.salespointframework.catalog"
})
public class SalespointConfig {
}
