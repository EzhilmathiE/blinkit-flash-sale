package com.blinkit.flashsale.catalog.service;

import com.blinkit.flashsale.catalog.domain.StockView;
import com.blinkit.flashsale.catalog.repository.StockViewRepository;
import com.blinkit.flashsale.catalog.web.dto.ProductResponse;
import com.blinkit.flashsale.catalog.web.dto.StoreProductsResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
public class CatalogQueryService {

    private static final Logger log = LoggerFactory.getLogger(CatalogQueryService.class);
    private static final String KEY_PREFIX = "catalog:store:";

    private final StockViewRepository stockViewRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final long cacheTtlSeconds;

    public CatalogQueryService(StockViewRepository stockViewRepository,
                               StringRedisTemplate redisTemplate,
                               ObjectMapper objectMapper,
                               @Value("${app.cache.store-products-ttl-seconds:30}") long cacheTtlSeconds) {
        this.stockViewRepository = stockViewRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    public StoreProductsResponse getStoreProducts(String storeId) {
        String key = KEY_PREFIX + storeId;

        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return objectMapper.readValue(cached, StoreProductsResponse.class);
            }
        } catch (Exception e) {
            log.warn("catalog redis read failed store={} err={}", storeId, e.toString());
        }

        List<StockView> rows = stockViewRepository.findByStoreIdOrderByProductIdAsc(storeId);
        List<ProductResponse> products = rows.stream()
                .map(v -> new ProductResponse(
                        v.getProductId(),
                        v.getTotalQty(),
                        v.getReservedQty(),
                        v.getAvailableQty(),
                        v.getUpdatedAt().toString()))
                .toList();
        StoreProductsResponse response = new StoreProductsResponse(storeId, products);

        try {
            redisTemplate.opsForValue().set(
                    key, objectMapper.writeValueAsString(response), Duration.ofSeconds(cacheTtlSeconds));
        } catch (Exception e) {
            log.warn("catalog redis write failed store={} err={}", storeId, e.toString());
        }

        return response;
    }
}