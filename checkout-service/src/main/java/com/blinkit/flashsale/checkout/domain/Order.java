package com.blinkit.flashsale.checkout.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private String userId;

    @Column(name = "store_id", nullable = false, updatable = false)
    private String storeId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private String productId;

    @Column(name = "qty", nullable = false, updatable = false)
    private Integer qty;

    @Column(name = "reservation_id", nullable = false, updatable = false)
    private UUID reservationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OrderStatus status;

    @Column(name = "amount_cents", nullable = false, updatable = false)
    private Integer amountCents;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Order() {
    }

    public Order(UUID id, String userId, String storeId, String productId, Integer qty,
                 UUID reservationId, Integer amountCents, String idempotencyKey, Instant now) {
        this.id = id;
        this.userId = userId;
        this.storeId = storeId;
        this.productId = productId;
        this.qty = qty;
        this.reservationId = reservationId;
        this.status = OrderStatus.PENDING_PAYMENT;
        this.amountCents = amountCents;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markConfirmed(Instant now) {
        if (this.status == OrderStatus.PENDING_PAYMENT) {
            this.status = OrderStatus.CONFIRMED;
            this.updatedAt = now;
        }
    }

    public void markCancelled(Instant now) {
        if (this.status == OrderStatus.PENDING_PAYMENT) {
            this.status = OrderStatus.CANCELLED;
            this.updatedAt = now;
        }
    }

    public UUID getId() { return id; }
    public String getUserId() { return userId; }
    public String getStoreId() { return storeId; }
    public String getProductId() { return productId; }
    public Integer getQty() { return qty; }
    public UUID getReservationId() { return reservationId; }
    public OrderStatus getStatus() { return status; }
    public Integer getAmountCents() { return amountCents; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}