package com.blinkit.flashsale.inventory.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class InventoryOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(InventoryOutboxRelay.class);

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;
    private final int batchSize;

    public InventoryOutboxRelay(JdbcTemplate jdbcTemplate,
                                TransactionTemplate transactionTemplate,
                                KafkaTemplate<String, String> kafkaTemplate,
                                ObjectMapper objectMapper,
                                @Value("${app.outbox.topic:flashsale.events}") String topic,
                                @Value("${app.outbox.batch-size:50}") int batchSize) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${app.outbox.relay-interval-ms:1000}")
    public void relay() {
        try {
            transactionTemplate.executeWithoutResult(status -> relayBatch());
        } catch (Exception e) {
            log.warn("inventory outbox relay cycle failed: {}", e.toString());
        }
    }

    private void relayBatch() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, aggregate_type, aggregate_id, event_type, partition_key, payload::text AS payload, attempts " +
                "FROM outbox_events WHERE published_at IS NULL " +
                "ORDER BY created_at ASC LIMIT ? FOR UPDATE SKIP LOCKED",
                batchSize);

        for (Map<String, Object> row : rows) {
            Object idObj = row.get("id");
            UUID id = (idObj instanceof UUID) ? (UUID) idObj : UUID.fromString(String.valueOf(idObj));
            String eventType = String.valueOf(row.get("event_type"));
            String partitionKey = String.valueOf(row.get("partition_key"));
            String payloadText = String.valueOf(row.get("payload"));
            int attempts = ((Number) row.get("attempts")).intValue();

            try {
                ObjectNode node = (ObjectNode) objectMapper.readTree(payloadText);
                node.put("event_id", id.toString());
                node.put("event_type", eventType);
                node.put("occurred_at", Instant.now().toString());
                String message = objectMapper.writeValueAsString(node);

                kafkaTemplate.send(topic, partitionKey, message).get(5, TimeUnit.SECONDS);
                jdbcTemplate.update(
                        "UPDATE outbox_events SET published_at = now(), attempts = attempts + 1 WHERE id = ?",
                        id);
            } catch (Exception e) {
                log.warn("inventory outbox publish failed id={} eventType={} attempts={} err={}",
                        id, eventType, attempts, e.toString());
                jdbcTemplate.update(
                        "UPDATE outbox_events SET attempts = attempts + 1 WHERE id = ?",
                        id);
                break;
            }
        }
    }
}