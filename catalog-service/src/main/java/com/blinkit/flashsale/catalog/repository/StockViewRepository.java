package com.blinkit.flashsale.catalog.repository;

import com.blinkit.flashsale.catalog.domain.StockView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockViewRepository extends JpaRepository<StockView, StockView.StockViewId> {
    List<StockView> findByStoreIdOrderByProductIdAsc(String storeId);
}