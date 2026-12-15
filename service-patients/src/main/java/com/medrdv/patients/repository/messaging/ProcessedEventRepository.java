package com.medrdv.patients.repository.messaging;


import com.medrdv.patients.entity.messaging.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent,UUID> {}
