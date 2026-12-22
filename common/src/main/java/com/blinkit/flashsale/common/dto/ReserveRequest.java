package com.blinkit.flashsale.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Request body for POST /api/cart/reserve.
 * JSON: {"store_id":"s1","product_id":"p1","qty":2}
 */
public record ReserveRequest(
        @JsonProperty("store_id") String storeId,
        @JsonProperty("product_id") String productId,
        @JsonProperty("qty") int qty
) {
}