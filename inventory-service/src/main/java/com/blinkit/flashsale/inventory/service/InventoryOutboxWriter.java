package com.blinkit.flashsale.inventory.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class InventoryOutboxWriter {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public InventoryOutboxWriter(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void writeStockEvent(String eventType, UUID reservationId, String storeId,
                                String productId, int qty, String status) {
        int total = 0;
        int reserved = 0;
        try {
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT total_qty, reserved_qty FROM inventory_stock WHERE store_id = ? AND product_id = ?",
                    storeId, productId);
            total = ((Number) row.get("total_qty")).intValue();
            reserved = ((Number) row.get("reserved_qty")).intValue();
        } catch (Exception ignored) {
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("store_id", storeId);
        payload.put("product_id", productId);
        payload.put("reservation_id", reservationId == null ? null : reservationId.toString());
        payload.put("qty", qty);
        payload.put("status", status);
        payload.put("total_qty", total);
        payload.put("reserved_qty", reserved);
        payload.put("available_qty", Math.max(0, total - reserved));

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("failed to serialize inventory outbox payload", e);
        }

        jdbcTemplate.update(
                "INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, partition_key, payload, attempts, created_at) " +
                "VALUES (?, 'INVENTORY', ?, ?, ?, CAST(? AS jsonb), 0, now())",
                UUID.randomUUID(), storeId + ":" + productId, eventType, productId, json);
    }
}