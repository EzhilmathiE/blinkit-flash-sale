package com.blinkit.flashsale.inventory.controller;

import com.blinkit.flashsale.inventory.entity.Reservation;
import com.blinkit.flashsale.inventory.service.ReservationLifecycleService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Internal endpoints protected by InternalAuthFilter (X-Internal-Token).
 * Called by checkout-service on day 2.
 */
@RestController
@RequestMapping("/internal/reservations")
public class InternalReservationController {

    private final ReservationLifecycleService lifecycleService;

    public InternalReservationController(ReservationLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> get(@PathVariable UUID id) {
        Reservation r = lifecycleService.get(id);
        return ResponseEntity.ok(Map.of(
                "id", r.getId().toString(),
                "status", r.getStatus().name(),
                "store_id", r.getStoreId(),
                "product_id", r.getProductId(),
                "qty", r.getQty(),
                "expires_at", r.getExpiresAt().toString()
        ));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<Map<String, Object>> confirm(@PathVariable UUID id) {
        Reservation r = lifecycleService.confirm(id);
        return ResponseEntity.ok(Map.of(
                "id", r.getId().toString(),
                "status", r.getStatus().name()
        ));
    }

    @PostMapping("/{id}/release")
    public ResponseEntity<Map<String, Object>> release(@PathVariable UUID id) {
        Reservation r = lifecycleService.release(id, Reservation.Status.RELEASED);
        return ResponseEntity.ok(Map.of(
                "id", r.getId().toString(),
                "status", r.getStatus().name()
        ));
    }
}