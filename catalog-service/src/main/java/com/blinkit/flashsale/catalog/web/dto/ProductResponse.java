package com.blinkit.flashsale.catalog.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ProductResponse(
        @JsonProperty("product_id") String productId,
        @JsonProperty("total_qty") int totalQty,
        @JsonProperty("reserved_qty") int reservedQty,
        @JsonProperty("available_qty") int availableQty,
        @JsonProperty("updated_at") String updatedAt
) {
}