package com.blinkit.flashsale.checkout;

import com.blinkit.flashsale.common.security.InternalAuthFilter;
import com.blinkit.flashsale.common.web.CorrelationIdFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Checkout service entry point.
 *
 * Registers the two shared servlet filters from the common module:
 *   1) CorrelationIdFilter (order 1, all URLs) - ensures every request/response
 *      carries X-Correlation-ID and MDC "correlationId" is populated for logs.
 *   2) InternalAuthFilter (order 2, /internal/* only) - guards service-to-service
 *      endpoints with the X-Internal-Token header (constant-time compare).
 *
 * Same filter order as inventory-service so behaviour is identical across services.
 */
@SpringBootApplication
@EnableScheduling
public class CheckoutServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CheckoutServiceApplication.class, args);
    }

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new CorrelationIdFilter());
        reg.addUrlPatterns("/*");
        reg.setOrder(1);
        return reg;
    }

    @Bean
    public FilterRegistrationBean<InternalAuthFilter> internalAuthFilter(
            @Value("${app.internal.token}") String internalToken) {
        FilterRegistrationBean<InternalAuthFilter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new InternalAuthFilter(internalToken));
        reg.addUrlPatterns("/internal/*");
        reg.setOrder(2);
        return reg;
    }
}