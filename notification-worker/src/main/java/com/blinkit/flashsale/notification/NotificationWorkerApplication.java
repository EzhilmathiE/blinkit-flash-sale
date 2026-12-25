package com.blinkit.flashsale.notification;

import com.blinkit.flashsale.common.security.InternalAuthFilter;
import com.blinkit.flashsale.common.web.CorrelationIdFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class NotificationWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationWorkerApplication.class, args);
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