package com.blinkit.flashsale.checkout.repository;

import com.blinkit.flashsale.checkout.domain.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, UUID> {
    List<PaymentEvent> findByOrderIdOrderByReceivedAtDesc(UUID orderId);
}