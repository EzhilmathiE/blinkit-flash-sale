package com.blinkit.flashsale.checkout.repository;

import com.blinkit.flashsale.checkout.domain.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
}