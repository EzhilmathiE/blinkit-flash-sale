package com.blinkit.flashsale.checkout.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(@Value("${app.inventory.base-url}") String baseUrl,
                           @Value("${app.internal.token}") String internalToken) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("X-Internal-Token", internalToken)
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