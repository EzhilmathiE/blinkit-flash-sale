package com.blinkit.flashsale.checkout.service;

import com.blinkit.flashsale.checkout.domain.Order;
import com.blinkit.flashsale.checkout.domain.OrderStatus;
import com.blinkit.flashsale.checkout.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class OrderTimeoutSweeper {

    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutSweeper.class);

    private final OrderRepository orderRepository;
    private final OrderTimeoutService orderTimeoutService;
    private final long timeoutSeconds;

    public OrderTimeoutSweeper(OrderRepository orderRepository,
                               OrderTimeoutService orderTimeoutService,
                               @Value("${app.order.payment-timeout-seconds:60}") long timeoutSeconds) {
        this.orderRepository = orderRepository;
        this.orderTimeoutService = orderTimeoutService;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Scheduled(fixedDelayString = "${app.order.sweeper-interval-ms:5000}")
    public void sweep() {
        try {
            Instant cutoff = Instant.now().minusSeconds(timeoutSeconds);
            List<Order> orders = orderRepository
                    .findTop50ByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(OrderStatus.PENDING_PAYMENT, cutoff);
            for (Order order : orders) {
                try {
                    orderTimeoutService.expireOrder(order.getId());
                } catch (Exception e) {
                    log.warn("order timeout sweep failed order={} err={}", order.getId(), e.toString());
                }
            }
        } catch (Exception e) {
            log.warn("order timeout sweep cycle failed: {}", e.toString());
        }
    }
}