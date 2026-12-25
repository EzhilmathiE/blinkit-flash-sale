package com.blinkit.flashsale.checkout.service;

import com.blinkit.flashsale.checkout.client.InventoryClient;
import com.blinkit.flashsale.checkout.domain.Order;
import com.blinkit.flashsale.checkout.domain.OrderStatus;
import com.blinkit.flashsale.checkout.domain.OutboxEvent;
import com.blinkit.flashsale.checkout.domain.PaymentEvent;
import com.blinkit.flashsale.checkout.domain.ProcessedEvent;
import com.blinkit.flashsale.checkout.repository.OrderRepository;
import com.blinkit.flashsale.checkout.repository.OutboxEventRepository;
import com.blinkit.flashsale.checkout.repository.PaymentEventRepository;
import com.blinkit.flashsale.checkout.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class WebhookService {

    private final SignatureVerifier signatureVerifier;
    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;
    private final OutboxEventRepository outboxEventRepository;

    public WebhookService(SignatureVerifier signatureVerifier,
                          ObjectMapper objectMapper,
                          ProcessedEventRepository processedEventRepository,
                          PaymentEventRepository paymentEventRepository,
                          OrderRepository orderRepository,
                          InventoryClient inventoryClient,
                          OutboxEventRepository outboxEventRepository) {
        this.signatureVerifier = signatureVerifier;
        this.objectMapper = objectMapper;
        this.processedEventRepository = processedEventRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.orderRepository = orderRepository;
        this.inventoryClient = inventoryClient;
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public void handle(String signatureHeader, byte[] rawBody) {
        signatureVerifier.verify(signatureHeader, rawBody);

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid json body");
        }

        String eventId = text(root, "event_id", "eventId");
        String type = text(root, "type", "event_type", "eventType");
        String orderIdText = text(root, "order_id", "orderId");
        if (eventId == null || type == null || orderIdText == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "missing event_id, type or order_id");
        }

        if (processedEventRepository.existsById(eventId)) {
            return;
        }

        UUID orderId;
        try {
            orderId = UUID.fromString(orderIdText);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid order_id");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "order not found"));

        Instant now = Instant.now();
        String raw = new String(rawBody, StandardCharsets.UTF_8);
        paymentEventRepository.save(new PaymentEvent(UUID.randomUUID(), eventId, type, orderId, raw, now));
        processedEventRepository.save(new ProcessedEvent(eventId, type, now));

        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            if ("payment.succeeded".equals(type) || "payment_succeeded".equals(type)) {
                inventoryClient.confirmReservation(order.getReservationId());
                order.markConfirmed(now);
                orderRepository.save(order);
                writeOutbox(order, "ORDER_CONFIRMED", now);
            } else if ("payment.failed".equals(type) || "payment_failed".equals(type)) {
                inventoryClient.releaseReservation(order.getReservationId());
                order.markCancelled(now);
                orderRepository.save(order);
                writeOutbox(order, "ORDER_CANCELLED", now);
            }
        }
    }

    // Helper: writes an ORDER_CONFIRMED / ORDER_CANCELLED row into checkout.outbox_events.
    // Same transaction as the order update -> no dual writes.
    private void writeOutbox(Order order, String eventType, Instant now) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("order_id", order.getId().toString());
        payload.put("reservation_id", order.getReservationId().toString());
        payload.put("user_id", order.getUserId());
        payload.put("store_id", order.getStoreId());
        payload.put("product_id", order.getProductId());
        payload.put("qty", order.getQty());
        payload.put("status", order.getStatus().name());
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("failed to serialize webhook outbox payload", e);
        }
        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                "ORDER",
                order.getId().toString(),
                eventType,
                order.getProductId(),
                json,
                null,
                0,
                now
        ));
    }

    private static String text(JsonNode node, String... names) {
        for (String name : names) {
            JsonNode v = node.get(name);
            if (v != null && !v.isNull()) {
                return v.asText();
            }
        }
        return null;
    }
}