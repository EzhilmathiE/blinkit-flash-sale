package com.blinkit.flashsale.checkout.web;

import com.blinkit.flashsale.checkout.service.CheckoutService;
import com.blinkit.flashsale.checkout.web.dto.CheckoutRequest;
import com.blinkit.flashsale.checkout.web.dto.OrderResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/checkout")
    public OrderResponse checkout(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                  @RequestHeader(value = "Authorization", required = false) String authHeader,
                                  @RequestBody CheckoutRequest request) {
        if (request == null || request.reservationId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "reservation_id is required");
        }
        return checkoutService.checkout(idempotencyKey, authHeader, request.reservationId());
    }

    @GetMapping("/orders/{id}")
    public OrderResponse getOrder(@PathVariable("id") UUID id,
                                  @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return checkoutService.getOrder(id, authHeader);
    }
}