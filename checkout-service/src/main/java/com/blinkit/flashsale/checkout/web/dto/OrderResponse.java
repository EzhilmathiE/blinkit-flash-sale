package com.blinkit.flashsale.checkout.web.dto;

import java.util.UUID;

public record OrderResponse(UUID id, String status) {
}