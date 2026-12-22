package com.blinkit.flashsale.inventory.repository;

import com.blinkit.flashsale.inventory.entity.InventoryStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

/**
 * The reserve query is the zero-oversell core.
 *
 * Postgres executes this UPDATE as a single atomic row operation:
 *   - acquires a row lock on (store_id, product_id)
 *   - evaluates WHERE reserved_qty + qty <= total_qty
 *   - increments reserved_qty only if stock is enough
 *   - returns 1 if updated, 0 if sold out
 *
 * Two concurrent requests cannot both see the same reserved_qty because the row lock
 * serializes them; the second waits, then re-evaluates against the updated value.
 * The CHECK constraint in Flyway is a second hard safety net.
 */
public interface InventoryStockRepository extends JpaRepository<InventoryStock, InventoryStock.InventoryStockId> {

    @Modifying
    @Query(value = """
            UPDATE inventory_stock
               SET reserved_qty = reserved_qty + :qty,
                   updated_at = :now
             WHERE store_id = :storeId
               AND product_id = :productId
               AND reserved_qty + :qty <= total_qty
            """, nativeQuery = true)
    int tryReserve(@Param("storeId") String storeId,
                   @Param("productId") String productId,
                   @Param("qty") int qty,
                   @Param("now") Instant now);

    @Modifying
    @Query(value = """
            UPDATE inventory_stock
               SET reserved_qty = reserved_qty - :qty,
                   updated_at = :now
             WHERE store_id = :storeId
               AND product_id = :productId
               AND reserved_qty >= :qty
            """, nativeQuery = true)
    int releaseReservedQty(@Param("storeId") String storeId,
                           @Param("productId") String productId,
                           @Param("qty") int qty,
                           @Param("now") Instant now);

    @Modifying
    @Query(value = """
            UPDATE inventory_stock
               SET total_qty = :stock,
                   reserved_qty = 0,
                   updated_at = :now
             WHERE store_id = :storeId
               AND product_id = :productId
            """, nativeQuery = true)
    int resetStock(@Param("storeId") String storeId,
                   @Param("productId") String productId,
                   @Param("stock") int stock,
                   @Param("now") Instant now);
}