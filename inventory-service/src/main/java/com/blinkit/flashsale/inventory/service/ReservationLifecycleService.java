package com.blinkit.flashsale.inventory.service;

import com.blinkit.flashsale.inventory.entity.Reservation;
import com.blinkit.flashsale.inventory.repository.InventoryStockRepository;
import com.blinkit.flashsale.inventory.repository.ReservationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Handles reservation state transitions:
 *   RESERVED -> CONFIRMED (payment ok; stock stays consumed)
 *   RESERVED -> RELEASED  (explicit release; stock returned)
 *   RESERVED -> EXPIRED   (TTL sweeper; stock returned)
 *
 * Every method is idempotent when called repeatedly on the same state.
 * Every real transition writes an outbox event in the same transaction.
 */
@Service
public class ReservationLifecycleService {

    private final ReservationRepository reservationRepository;
    private final InventoryStockRepository stockRepository;
    private final InventoryOutboxWriter outboxWriter;

    public ReservationLifecycleService(ReservationRepository reservationRepository,
                                       InventoryStockRepository stockRepository,
                                       InventoryOutboxWriter outboxWriter) {
        this.reservationRepository = reservationRepository;
        this.stockRepository = stockRepository;
        this.outboxWriter = outboxWriter;
    }

    @Transactional(readOnly = true)
    public Reservation get(UUID id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Reservation not found"));
    }

    @Transactional
    public Reservation confirm(UUID id) {
        Reservation r = get(id);
        if (r.getStatus() == Reservation.Status.CONFIRMED) {
            return r; // idempotent: already confirmed
        }
        if (r.getStatus() != Reservation.Status.RESERVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot confirm reservation in status " + r.getStatus());
        }
        r.setStatus(Reservation.Status.CONFIRMED);
        Reservation saved = reservationRepository.save(r);

        outboxWriter.writeStockEvent(
                "RESERVATION_CONFIRMED",
                saved.getId(),
                saved.getStoreId(),
                saved.getProductId(),
                saved.getQty(),
                saved.getStatus().name());

        return saved;
    }

    @Transactional
    public Reservation release(UUID id, Reservation.Status targetStatus) {
        if (targetStatus != Reservation.Status.RELEASED && targetStatus != Reservation.Status.EXPIRED) {
            throw new IllegalArgumentException("targetStatus must be RELEASED or EXPIRED");
        }
        Reservation r = get(id);
        if (r.getStatus() == Reservation.Status.RELEASED
                || r.getStatus() == Reservation.Status.EXPIRED
                || r.getStatus() == Reservation.Status.CONFIRMED) {
            return r; // idempotent / never release a confirmed reservation
        }

        // Return stock in the same transaction.
        stockRepository.releaseReservedQty(
                r.getStoreId(), r.getProductId(), r.getQty(), Instant.now());

        r.setStatus(targetStatus);
        Reservation saved = reservationRepository.save(r);

        String eventType = targetStatus == Reservation.Status.EXPIRED
                ? "STOCK_EXPIRED" : "STOCK_RELEASED";
        outboxWriter.writeStockEvent(
                eventType,
                saved.getId(),
                saved.getStoreId(),
                saved.getProductId(),
                saved.getQty(),
                saved.getStatus().name());

        return saved;
    }

    /**
     * Called by the sweeper. Each expired reservation is released in its own transaction
     * by calling release(id, EXPIRED).
     */
    @Transactional(readOnly = true)
    public List<Reservation> findExpired(Instant now) {
        return reservationRepository.findByStatusAndExpiresAtBefore(Reservation.Status.RESERVED, now);
    }
}