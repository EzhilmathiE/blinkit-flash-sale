package com.blinkit.flashsale.catalog.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "stock_view")
@IdClass(StockView.StockViewId.class)
public class StockView {

    @Id
    @Column(name = "store_id", nullable = false)
    private String storeId;

    @Id
    @Column(name = "product_id", nullable = false)
    private String productId;

    @Column(name = "total_qty", nullable = false)
    private Integer totalQty;

    @Column(name = "reserved_qty", nullable = false)
    private Integer reservedQty;

    @Column(name = "available_qty", nullable = false)
    private Integer availableQty;

    @Column(name = "last_event_type")
    private String lastEventType;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StockView() {
    }

    public StockView(String storeId, String productId) {
        this.storeId = storeId;
        this.productId = productId;
        this.totalQty = 0;
        this.reservedQty = 0;
        this.availableQty = 0;
        this.updatedAt = Instant.now();
    }

    public void apply(int totalQty, int reservedQty, String eventType, Instant now) {
        this.totalQty = totalQty;
        this.reservedQty = reservedQty;
        this.availableQty = Math.max(0, totalQty - reservedQty);
        this.lastEventType = eventType;
        this.updatedAt = now;
    }

    public String getStoreId() { return storeId; }
    public String getProductId() { return productId; }
    public Integer getTotalQty() { return totalQty; }
    public Integer getReservedQty() { return reservedQty; }
    public Integer getAvailableQty() { return availableQty; }
    public String getLastEventType() { return lastEventType; }
    public Instant getUpdatedAt() { return updatedAt; }

    public static class StockViewId implements Serializable {
        private String storeId;
        private String productId;

        public StockViewId() {
        }

        public StockViewId(String storeId, String productId) {
            this.storeId = storeId;
            this.productId = productId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StockViewId that)) return false;
            return Objects.equals(storeId, that.storeId)
                    && Objects.equals(productId, that.productId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(storeId, productId);
        }
    }
}