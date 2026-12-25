package com.blinkit.flashsale.checkout.service;

import com.blinkit.flashsale.checkout.client.InventoryClient;
import com.blinkit.flashsale.checkout.domain.Order;
import com.blinkit.flashsale.checkout.domain.OrderStatus;
import com.blinkit.flashsale.checkout.domain.OutboxEvent;
import com.blinkit.flashsale.checkout.repository.OrderRepository;
import com.blinkit.flashsale.checkout.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderTimeoutService {

    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutService.class);

    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final InventoryClient inventoryClient;
    private final ObjectMapper objectMapper;
    private final long timeoutSeconds;

    public OrderTimeoutService(OrderRepository orderRepository,
                               OutboxEventRepository outboxEventRepository,
                               InventoryClient inventoryClient,
                               ObjectMapper objectMapper,
                               @Value("${app.order.payment-timeout-seconds:60}") long timeoutSeconds) {
        this.orderRepository = orderRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.inventoryClient = inventoryClient;
        this.objectMapper = objectMapper;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Transactional
    public void expireOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return;
        }
        Instant cutoff = Instant.now().minusSeconds(timeoutSeconds);
        if (order.getCreatedAt().isAfter(cutoff)) {
            return;
        }

        try {
            inventoryClient.releaseReservation(order.getReservationId());
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            if (code != 404 && code != 409) {
                throw e;
            }
        }

        Instant now = Instant.now();
        order.markCancelled(now);
        orderRepository.save(order);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("order_id", order.getId().toString());
        payload.put("reservation_id", order.getReservationId().toString());
        payload.put("user_id", order.getUserId());
        payload.put("store_id", order.getStoreId());
        payload.put("product_id", order.getProductId());
        payload.put("qty", order.getQty());
        payload.put("status", "CANCELLED");

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("failed to serialize timeout outbox payload", e);
        }

        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                "ORDER",
                order.getId().toString(),
                "ORDER_CANCELLED",
                order.getProductId(),
                payloadJson,
                null,
                0,
                now
        ));
        log.info("order timed out and cancelled order={}", order.getId());
    }
}