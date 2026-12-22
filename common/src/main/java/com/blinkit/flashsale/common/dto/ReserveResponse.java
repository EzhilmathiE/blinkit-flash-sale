package com.blinkit.flashsale.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response body for POST /api/cart/reserve.
 * JSON: {"reservation_id":"uuid"}
 */
public record ReserveResponse(
        @JsonProperty("reservation_id") String reservationId
) {
}