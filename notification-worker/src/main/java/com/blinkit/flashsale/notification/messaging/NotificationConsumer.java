package com.blinkit.flashsale.notification.messaging;

import com.blinkit.flashsale.notification.domain.ProcessedEvent;
import com.blinkit.flashsale.notification.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Component
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);
    private static final Set<String> NOTIFY_TYPES = Set.of(
            "ORDER_CREATED", "ORDER_CONFIRMED", "ORDER_CANCELLED");

    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    public NotificationConsumer(ProcessedEventRepository processedEventRepository,
                                ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.events.topic:flashsale.events}")
    @Transactional
    public void onMessage(String message) {
        try {
            JsonNode root = objectMapper.readTree(message);
            String eventId = text(root, "event_id");
            String eventType = text(root, "event_type");
            if (eventId == null || eventType == null || !NOTIFY_TYPES.contains(eventType)) {
                return;
            }
            if (processedEventRepository.existsById(eventId)) {
                return;
            }
            String orderId = text(root, "order_id");
            String userId = text(root, "user_id");
            String status = text(root, "status");
            log.info("NOTIFY event={} order={} user={} status={}", eventType, orderId, userId, status);
            processedEventRepository.save(new ProcessedEvent(eventId, eventType, Instant.now()));
        } catch (Exception e) {
            log.warn("notification processing failed: {}", e.toString());
        }
    }

    private static String text(JsonNode node, String name) {
        JsonNode v = node.get(name);
        return (v == null || v.isNull()) ? null : v.asText();
    }
}