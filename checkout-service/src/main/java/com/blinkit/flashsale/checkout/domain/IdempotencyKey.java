package com.blinkit.flashsale.checkout.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKey {

    @Id
    @Column(name = "key", nullable = false, updatable = false)
    private String key;

    @Column(name = "user_id", nullable = false, updatable = false)
    private String userId;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected IdempotencyKey() {
    }

    public IdempotencyKey(String key, String userId, UUID orderId, Instant createdAt) {
        this.key = key;
        this.userId = userId;
        this.orderId = orderId;
        this.createdAt = createdAt;
    }

    public String getKey() { return key; }
    public String getUserId() { return userId; }
    public UUID getOrderId() { return orderId; }
    public Instant getCreatedAt() { return createdAt; }
}