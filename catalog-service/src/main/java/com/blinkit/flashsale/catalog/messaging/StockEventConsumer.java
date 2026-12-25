package com.blinkit.flashsale.catalog.messaging;

import com.blinkit.flashsale.catalog.service.CatalogProjectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class StockEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(StockEventConsumer.class);

    private final CatalogProjectionService projectionService;

    public StockEventConsumer(CatalogProjectionService projectionService) {
        this.projectionService = projectionService;
    }

    @KafkaListener(topics = "${app.events.topic:flashsale.events}")
    public void onMessage(String message) {
        try {
            projectionService.applyEvent(message);
        } catch (Exception e) {
            log.warn("catalog event processing failed: {}", e.toString());
        }
    }
}