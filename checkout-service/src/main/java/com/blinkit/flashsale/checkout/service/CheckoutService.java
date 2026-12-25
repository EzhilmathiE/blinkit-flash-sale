package com.blinkit.flashsale.checkout.service;

import com.blinkit.flashsale.checkout.client.InventoryClient;
import com.blinkit.flashsale.checkout.domain.IdempotencyKey;
import com.blinkit.flashsale.checkout.domain.Order;
import com.blinkit.flashsale.checkout.repository.IdempotencyKeyRepository;
import com.blinkit.flashsale.checkout.repository.OrderRepository;
import com.blinkit.flashsale.checkout.web.dto.OrderResponse;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class CheckoutService {

    private final CheckoutTxService checkoutTxService;
    private final OrderRepository orderRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final InventoryClient inventoryClient;
    private final MockPaymentProvider mockPaymentProvider;

       public CheckoutService(CheckoutTxService checkoutTxService,
                           OrderRepository orderRepository,
                           IdempotencyKeyRepository idempotencyKeyRepository,
                           InventoryClient inventoryClient,
                           MockPaymentProvider mockPaymentProvider) {
        this.checkoutTxService = checkoutTxService;
        this.orderRepository = orderRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.inventoryClient = inventoryClient;
        this.mockPaymentProvider = mockPaymentProvider;
    }

    public OrderResponse checkout(String idempotencyKey, String authHeader, UUID reservationId) {
        String userId = requireUserId(authHeader);

        Optional<IdempotencyKey> existingKey = idempotencyKeyRepository.findById(idempotencyKey);
        if (existingKey.isPresent()) {
            Order order = orderRepository.findById(existingKey.get().getOrderId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "idempotency key points to missing order"));
            return toResponse(order);
        }

        Optional<Order> existingReservation = orderRepository.findByReservationId(reservationId);
        if (existingReservation.isPresent()) {
            return toResponse(existingReservation.get());
        }

        JsonNode node = inventoryClient.getReservation(reservationId);
        if (node == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "reservation not found");
        }
        JsonNode r = (node.has("reservation") && node.get("reservation").isObject()) ? node.get("reservation") : node;

        String status = text(r, "status");
        if (!"RESERVED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "reservation not RESERVED: " + status);
        }

        String storeId = text(r, "store_id", "storeId");
        String productId = text(r, "product_id", "productId");
        Integer qty = intVal(r, "qty", "quantity");
        if (storeId == null || productId == null || qty == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "reservation missing store/product/qty");
        }

        try {
             Order order = checkoutTxService.createOrder(reservationId, userId, idempotencyKey,
                    storeId, productId, qty, Instant.now());
            mockPaymentProvider.schedulePayment(order);
            return toResponse(order);
        } catch (DataIntegrityViolationException e) {
            Optional<IdempotencyKey> key = idempotencyKeyRepository.findById(idempotencyKey);
            if (key.isPresent()) {
                Order order = orderRepository.findById(key.get().getOrderId()).orElseThrow(() -> e);
                return toResponse(order);
            }
            Order order = orderRepository.findByReservationId(reservationId).orElseThrow(() -> e);
            return toResponse(order);
        }
    }

    public OrderResponse getOrder(UUID id, String authHeader) {
        requireUserId(authHeader);
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "order not found"));
        return toResponse(order);
    }

    private static OrderResponse toResponse(Order order) {
        return new OrderResponse(order.getId(), order.getStatus().name());
    }

    private static String requireUserId(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ") || authHeader.length() <= 7) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "missing or invalid Authorization bearer token");
        }
        return authHeader.substring(7);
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

    private static Integer intVal(JsonNode node, String... names) {
        for (String name : names) {
            JsonNode v = node.get(name);
            if (v != null && !v.isNull()) {
                return v.asInt();
            }
        }
        return null;
    }
}