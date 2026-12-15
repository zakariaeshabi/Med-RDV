package com.medrdv.rendezvous.repository.messaging;


import com.medrdv.rendezvous.entity.messaging.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent,UUID> {}
