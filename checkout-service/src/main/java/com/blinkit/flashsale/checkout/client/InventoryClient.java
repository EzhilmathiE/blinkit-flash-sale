package com.blinkit.flashsale.checkout.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.UUID;

@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(@Value("${app.inventory.base-url}") String baseUrl,
                           @Value("${app.internal.token}") String internalToken,
                           @Value("${app.inventory.connect-timeout-ms:1000}") long connectTimeoutMs,
                           @Value("${app.inventory.read-timeout-ms:2000}") long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .requestFactory(factory)
                .build();
    }

    public JsonNode getReservation(UUID id) {
        try {
            return restClient.get()
                    .uri("/internal/reservations/{id}", id)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return null;
            }
            throw e;
        }
    }

    public void confirmReservation(UUID id) {
        restClient.post()
                .uri("/internal/reservations/{id}/confirm", id)
                .retrieve()
                .toBodilessEntity();
    }

    public void releaseReservation(UUID id) {
        restClient.post()
                .uri("/internal/reservations/{id}/release", id)
                .retrieve()
                .toBodilessEntity();
    }
}