package com.blinkit.flashsale.checkout.service;

import com.blinkit.flashsale.checkout.domain.IdempotencyKey;
import com.blinkit.flashsale.checkout.domain.Order;
import com.blinkit.flashsale.checkout.domain.OutboxEvent;
import com.blinkit.flashsale.checkout.repository.IdempotencyKeyRepository;
import com.blinkit.flashsale.checkout.repository.OrderRepository;
import com.blinkit.flashsale.checkout.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class CheckoutTxService {

    private final OrderRepository orderRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public CheckoutTxService(OrderRepository orderRepository,
                             IdempotencyKeyRepository idempotencyKeyRepository,
                             OutboxEventRepository outboxEventRepository,
                             ObjectMapper objectMapper) {
        this.orderRepository = orderRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Order createOrder(UUID reservationId, String userId, String idempotencyKey,
                             String storeId, String productId, int qty, Instant now) {
        Optional<IdempotencyKey> existing = idempotencyKeyRepository.findById(idempotencyKey);
        if (existing.isPresent()) {
            return orderRepository.findById(existing.get().getOrderId())
                    .orElseThrow(() -> new IllegalStateException("idempotency key points to missing order"));
        }

        UUID orderId = UUID.randomUUID();
        int amountCents = qty * 100;
        Order order = new Order(orderId, userId, storeId, productId, qty,
                reservationId, amountCents, idempotencyKey, now);
        orderRepository.save(order);

        idempotencyKeyRepository.save(new IdempotencyKey(idempotencyKey, userId, orderId, now));

        Map<String, Object> payloadMap = new LinkedHashMap<>();
        payloadMap.put("order_id", orderId.toString());
        payloadMap.put("reservation_id", reservationId.toString());
        payloadMap.put("user_id", userId);
        payloadMap.put("store_id", storeId);
        payloadMap.put("product_id", productId);
        payloadMap.put("qty", qty);
        payloadMap.put("status", "PENDING_PAYMENT");
        String payload;
        try {
            payload = objectMapper.writeValueAsString(payloadMap);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize outbox payload", e);
        }

        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                "ORDER",
                orderId.toString(),
                "ORDER_CREATED",
                productId,
                payload,
                null,
                0,
                now
        ));

        return order;
    }
}