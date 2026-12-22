package com.blinkit.flashsale.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Test hook request for POST /api/eval/setup.
 * Defensive: "users" may be an integer count or an array of user ids.
 */
public record EvalSetupRequest(
        @JsonProperty("store_id") String storeId,
        @JsonProperty("product_id") String productId,
        @JsonProperty("stock") int stock,
        @JsonProperty("users") JsonNode users
) {
}