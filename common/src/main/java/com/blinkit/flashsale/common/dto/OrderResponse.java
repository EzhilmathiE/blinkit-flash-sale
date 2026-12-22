package com.blinkit.flashsale.common.dto;

/**
 * Response for POST /api/checkout and GET /api/orders/:id.
 * JSON: {"id":"uuid","status":"CONFIRMED"}
 */
public record OrderResponse(
        String id,
        String status
) {
}