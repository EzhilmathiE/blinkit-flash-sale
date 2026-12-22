package com.blinkit.flashsale.inventory.repository;

import com.blinkit.flashsale.inventory.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    List<Reservation> findByStatusAndExpiresAtBefore(Reservation.Status status, Instant now);
}