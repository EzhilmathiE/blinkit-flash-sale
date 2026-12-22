package com.blinkit.flashsale.inventory.service;

import com.blinkit.flashsale.inventory.entity.Reservation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Every 2 seconds, find RESERVED reservations past their expires_at and release them.
 * Runs on the scheduler thread configured by @EnableScheduling in the main class.
 */
@Component
public class ReservationSweeper {

    private static final Logger log = LoggerFactory.getLogger(ReservationSweeper.class);

    private final ReservationLifecycleService lifecycleService;

    public ReservationSweeper(ReservationLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @Scheduled(fixedDelayString = "${app.sweeper-interval-ms:2000}")
    public void sweepExpired() {
        List<Reservation> expired = lifecycleService.findExpired(Instant.now());
        for (Reservation r : expired) {
            try {
                lifecycleService.release(r.getId(), Reservation.Status.EXPIRED);
                log.info("Expired reservation id={} store={} product={} qty={}",
                        r.getId(), r.getStoreId(), r.getProductId(), r.getQty());
            } catch (Exception e) {
                log.warn("Failed to expire reservation id={}: {}", r.getId(), e.getMessage());
            }
        }
    }
}