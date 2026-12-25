package com.blinkit.flashsale.catalog.service;

import com.blinkit.flashsale.catalog.domain.ProcessedEvent;
import com.blinkit.flashsale.catalog.domain.StockView;
import com.blinkit.flashsale.catalog.repository.ProcessedEventRepository;
import com.blinkit.flashsale.catalog.repository.StockViewRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
public class CatalogProjectionService {

    private static final Logger log = LoggerFactory.getLogger(CatalogProjectionService.class);
    private static final Set<String> STOCK_EVENT_TYPES = Set.of(
            "STOCK_SET",
            "STOCK_RESERVED",
            "RESERVATION_CONFIRMED",
            "STOCK_RELEASED",
            "STOCK_EXPIRED"
    );

    private final StockViewRepository stockViewRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;

    public CatalogProjectionService(StockViewRepository stockViewRepository,
                                    ProcessedEventRepository processedEventRepository,
                                    ObjectMapper objectMapper,
                                    StringRedisTemplate redisTemplate) {
        this.stockViewRepository = stockViewRepository;
        this.processedEventRepository = processedEventRepository;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public void applyEvent(String message) {
        JsonNode root;
        try {
            root = objectMapper.readTree(message);
        } catch (Exception e) {
            log.warn("catalog ignoring invalid json: {}", e.toString());
            return;
        }

        String eventId = text(root, "event_id");
        String eventType = text(root, "event_type");
        if (eventId == null || eventType == null || !STOCK_EVENT_TYPES.contains(eventType)) {
            return;
        }
        if (processedEventRepository.existsById(eventId)) {
            return;
        }

        String storeId = text(root, "store_id");
        String productId = text(root, "product_id");
        if (storeId == null || productId == null) {
            return;
        }

        int totalQty = root.path("total_qty").asInt(0);
        int reservedQty = root.path("reserved_qty").asInt(0);
        Instant now = Instant.now();

        StockView.StockViewId id = new StockView.StockViewId(storeId, productId);
        StockView view = stockViewRepository.findById(id)
                .orElseGet(() -> new StockView(storeId, productId));
        view.apply(totalQty, reservedQty, eventType, now);
        stockViewRepository.save(view);

        processedEventRepository.save(new ProcessedEvent(eventId, eventType, now));

        try {
            redisTemplate.delete("catalog:store:" + storeId);
        } catch (Exception e) {
            log.warn("redis cache evict failed store={} err={}", storeId, e.toString());
        }
    }

    private static String text(JsonNode node, String name) {
        JsonNode v = node.get(name);
        return (v == null || v.isNull()) ? null : v.asText();
    }
}