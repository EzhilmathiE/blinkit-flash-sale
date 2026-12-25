package com.blinkit.flashsale.checkout.repository;

import com.blinkit.flashsale.checkout.domain.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, String> {
}