package com.blinkit.flashsale.catalog.repository;

import com.blinkit.flashsale.catalog.domain.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}