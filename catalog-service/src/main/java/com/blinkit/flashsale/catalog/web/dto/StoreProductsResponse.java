package com.blinkit.flashsale.catalog.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record StoreProductsResponse(
        @JsonProperty("store_id") String storeId,
        @JsonProperty("products") List<ProductResponse> products
) {
}