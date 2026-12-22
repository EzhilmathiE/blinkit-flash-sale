package com.blinkit.flashsale.inventory;

import com.blinkit.flashsale.common.security.InternalAuthFilter;
import com.blinkit.flashsale.common.web.CorrelationIdFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for inventory-service (port 8081).
 *
 * This service is the source of truth for stock per store+product.
 * It owns:
 *  - atomic reserve (zero oversell)
 *  - reservation TTL + sweeper
 *  - internal confirm/release endpoints used by checkout-service
 */
@SpringBootApplication
@EnableScheduling // required for the reservation TTL sweeper (added in a later step)
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }

    /**
     * Registers CorrelationIdFilter for all URLs.
     * Order 1 so it runs before auth/logging.
     */
    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> bean = new FilterRegistrationBean<>();
        bean.setFilter(new CorrelationIdFilter());
        bean.addUrlPatterns("/*");
        bean.setOrder(1);
        return bean;
    }

    /**
     * Registers InternalAuthFilter only for /internal/** paths.
     * Token comes from app.internal-token (mapped from INTERNAL_AUTH_TOKEN env var).
     */
    @Bean
    public FilterRegistrationBean<InternalAuthFilter> internalAuthFilter(
            @Value("${app.internal-token}") String internalToken) {
        FilterRegistrationBean<InternalAuthFilter> bean = new FilterRegistrationBean<>();
        bean.setFilter(new InternalAuthFilter(internalToken));
        bean.addUrlPatterns("/internal/*");
        bean.setOrder(2);
        return bean;
    }
}