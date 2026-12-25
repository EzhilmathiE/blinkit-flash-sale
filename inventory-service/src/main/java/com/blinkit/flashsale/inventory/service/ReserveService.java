package com.blinkit.flashsale.inventory.service;

import com.blinkit.flashsale.common.dto.ReserveRequest;
import com.blinkit.flashsale.inventory.entity.Reservation;
import com.blinkit.flashsale.inventory.repository.InventoryStockRepository;
import com.blinkit.flashsale.inventory.repository.ReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

/**
 * Core of M2: zero-oversell reserve.
 *
 * One transaction:
 *   1. atomic UPDATE on inventory_stock:
 *      reserved_qty + qty <= total_qty  (row lock serializes concurrent calls)
 *   2. if 0 rows updated -> 409 sold out
 *   3. insert Reservation with expires_at = now + TTL
 *   4. insert outbox event STOCK_RESERVED in the same transaction
 */
@Service
public class ReserveService {

    private final InventoryStockRepository stockRepository;
    private final ReservationRepository reservationRepository;
    private final InventoryOutboxWriter outboxWriter;
    private final long reservationTtlSeconds;

    public ReserveService(InventoryStockRepository stockRepository,
                          ReservationRepository reservationRepository,
                          InventoryOutboxWriter outboxWriter,
                          @Value("${app.reservation-ttl-seconds}") long reservationTtlSeconds) {
        this.stockRepository = stockRepository;
        this.reservationRepository = reservationRepository;
        this.outboxWriter = outboxWriter;
        this.reservationTtlSeconds = reservationTtlSeconds;
    }

    @Transactional
    public Reservation reserve(String userId, ReserveRequest request) {
        if (request.qty() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "qty must be > 0");
        }
        if (request.storeId() == null || request.storeId().isBlank()
                || request.productId() == null || request.productId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "store_id and product_id are required");
        }

        Instant now = Instant.now();

        // ATOMIC reserve. 1 = reserved, 0 = not enough stock or unknown row.
        int updated = stockRepository.tryReserve(
                request.storeId(), request.productId(), request.qty(), now);

        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sold out");
        }

        Reservation reservation = new Reservation(
                request.storeId(),
                request.productId(),
                userId,
                request.qty(),
                now.plusSeconds(reservationTtlSeconds)
        );
        Reservation saved = reservationRepository.save(reservation);

        outboxWriter.writeStockEvent(
                "STOCK_RESERVED",
                saved.getId(),
                request.storeId(),
                request.productId(),
                request.qty(),
                saved.getStatus().name());

        return saved;
    }
}