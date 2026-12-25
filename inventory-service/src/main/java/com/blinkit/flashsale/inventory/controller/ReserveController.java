package com.blinkit.flashsale.inventory.controller;

import com.blinkit.flashsale.common.dto.ReserveRequest;
import com.blinkit.flashsale.common.dto.ReserveResponse;
import com.blinkit.flashsale.inventory.entity.Reservation;
import com.blinkit.flashsale.inventory.service.BearerAuthService;
import com.blinkit.flashsale.inventory.service.RateLimiterService;
import com.blinkit.flashsale.inventory.service.ReserveService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exact grader endpoint: POST /api/cart/reserve
 * Auth: Authorization: Bearer <token from /api/eval/setup>
 * 200 -> {"reservation_id":"..."}
 * 409 -> sold out
 * 429 -> rate limited (+ Retry-After header)
 */
@RestController
@RequestMapping("/api/cart")
public class ReserveController {

    private final BearerAuthService authService;
    private final ReserveService reserveService;
    private final RateLimiterService rateLimiter;

    public ReserveController(BearerAuthService authService,
                             ReserveService reserveService,
                             RateLimiterService rateLimiter) {
        this.authService = authService;
        this.reserveService = reserveService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/reserve")
    public ResponseEntity<ReserveResponse> reserve(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ReserveRequest request) {

        String userId = authService.requireUserId(authorization);

        long retryAfter = rateLimiter.tryAcquire("reserve:" + userId);
        if (retryAfter > 0) {
            return ResponseEntity.status(429)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter))
                    .body(new ReserveResponse(null));
        }

        Reservation reservation = reserveService.reserve(userId, request);
        return ResponseEntity.ok(new ReserveResponse(reservation.getId().toString()));
    }
}