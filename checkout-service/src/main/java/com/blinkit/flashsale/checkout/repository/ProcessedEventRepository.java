package com.blinkit.flashsale.checkout.repository;

import com.blinkit.flashsale.checkout.domain.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}