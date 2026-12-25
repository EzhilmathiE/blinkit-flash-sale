package com.blinkit.flashsale.checkout.service;

import com.blinkit.flashsale.checkout.domain.Order;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Component
public class MockPaymentProvider {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentProvider.class);

    private final boolean enabled;
    private final long delayMs;
    private final double successRate;
    private final String secret;
    private final String webhookUrl;
    private final ObjectMapper objectMapper;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public MockPaymentProvider(@Value("${app.payment.mock-enabled:true}") boolean enabled,
                               @Value("${app.payment.mock-delay-ms:1500}") long delayMs,
                               @Value("${app.payment.mock-success-rate:1.0}") double successRate,
                               @Value("${app.payment.webhook-secret}") String secret,
                               @Value("${app.payment.mock-webhook-url:http://localhost:8083/api/payments/webhook}") String webhookUrl,
                               ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.delayMs = delayMs;
        this.successRate = successRate;
        this.secret = secret;
        this.webhookUrl = webhookUrl;
        this.objectMapper = objectMapper;
    }

    public void schedulePayment(Order order) {
        if (!enabled) {
            return;
        }
        scheduler.schedule(() -> send(order), Math.max(0, delayMs), TimeUnit.MILLISECONDS);
    }

    private void send(Order order) {
        boolean success = successRate >= 1.0
                || ThreadLocalRandom.current().nextDouble() < successRate;
        String type = success ? "payment.succeeded" : "payment.failed";
        String eventId = "evt_" + UUID.randomUUID();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event_id", eventId);
        payload.put("type", type);
        payload.put("order_id", order.getId().toString());
        payload.put("reservation_id", order.getReservationId().toString());
        payload.put("amount_cents", order.getAmountCents());
        payload.put("occurred_at", Instant.now().toString());

        String raw;
        try {
            raw = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.error("mock payment serialize failed order={}", order.getId(), e);
            return;
        }

        long timestamp = Instant.now().getEpochSecond();
        String signature = SignatureSupport.header(timestamp, secret, raw);

        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(webhookUrl))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("X-Signature", signature)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(raw.getBytes(StandardCharsets.UTF_8)))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    log.info("mock payment webhook delivered order={} type={} status={}",
                            order.getId(), type, response.statusCode());
                    return;
                }
                log.warn("mock payment webhook non-2xx order={} attempt={} status={} body={}",
                        order.getId(), attempt, response.statusCode(), response.body());
            } catch (Exception e) {
                log.warn("mock payment webhook failed order={} attempt={} err={}",
                        order.getId(), attempt, e.toString());
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.error("mock payment webhook gave up order={} type={}", order.getId(), type);
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }
}