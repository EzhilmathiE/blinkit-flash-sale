package com.blinkit.flashsale.notification.repository;

import com.blinkit.flashsale.notification.domain.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}