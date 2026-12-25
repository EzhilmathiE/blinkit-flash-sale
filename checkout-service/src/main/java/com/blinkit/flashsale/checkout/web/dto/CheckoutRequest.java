package com.blinkit.flashsale.checkout.web.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.UUID;

public record CheckoutRequest(
        @JsonProperty("reservation_id")
        @JsonAlias({"reservationId"})
        UUID reservationId
) {
}