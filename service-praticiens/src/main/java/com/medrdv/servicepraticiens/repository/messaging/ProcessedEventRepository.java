package com.medrdv.servicepraticiens.repository.messaging;


import com.medrdv.servicepraticiens.entity.messaging.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent,UUID> {}
