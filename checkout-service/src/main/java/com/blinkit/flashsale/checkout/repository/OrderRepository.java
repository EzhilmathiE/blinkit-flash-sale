package com.blinkit.flashsale.checkout.repository;

import com.blinkit.flashsale.checkout.domain.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    Optional<Order> findByReservationId(UUID reservationId);
}