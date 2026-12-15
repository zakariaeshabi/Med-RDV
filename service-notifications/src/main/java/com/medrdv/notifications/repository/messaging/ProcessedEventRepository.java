package com.medrdv.notifications.repository.messaging;


import com.medrdv.notifications.entity.messaging.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent,UUID> {}
