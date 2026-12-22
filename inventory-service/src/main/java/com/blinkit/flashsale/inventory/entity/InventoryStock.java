package com.blinkit.flashsale.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * Maps to inventory_stock: source of truth for stock per store+product.
 * Composite primary key is (store_id, product_id), so we use @IdClass.
 */
@Entity
@Table(name = "inventory_stock")
@IdClass(InventoryStock.InventoryStockId.class)
public class InventoryStock {

    @Id
    @Column(name = "store_id", nullable = false)
    private String storeId;

    @Id
    @Column(name = "product_id", nullable = false)
    private String productId;

    @Column(name = "total_qty", nullable = false)
    private int totalQty;

    @Column(name = "reserved_qty", nullable = false)
    private int reservedQty;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InventoryStock() {
        // JPA
    }

    public InventoryStock(String storeId, String productId, int totalQty) {
        this.storeId = storeId;
        this.productId = productId;
        this.totalQty = totalQty;
        this.reservedQty = 0;
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getStoreId() {
        return storeId;
    }

    public String getProductId() {
        return productId;
    }

    public int getTotalQty() {
        return totalQty;
    }

    public void setTotalQty(int totalQty) {
        this.totalQty = totalQty;
    }

    public int getReservedQty() {
        return reservedQty;
    }

    public void setReservedQty(int reservedQty) {
        this.reservedQty = reservedQty;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public static class InventoryStockId implements Serializable {
        private String storeId;
        private String productId;

        public InventoryStockId() {
        }

        public InventoryStockId(String storeId, String productId) {
            this.storeId = storeId;
            this.productId = productId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof InventoryStockId that)) return false;
            return Objects.equals(storeId, that.storeId)
                    && Objects.equals(productId, that.productId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(storeId, productId);
        }
    }
}