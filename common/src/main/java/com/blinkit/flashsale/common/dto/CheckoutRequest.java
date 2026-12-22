package com.blinkit.flashsale.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Request body for POST /api/checkout.
 * JSON: {"reservation_id":"uuid"}
 */
public record CheckoutRequest(
        @JsonProperty("reservation_id") String reservationId
) {
}