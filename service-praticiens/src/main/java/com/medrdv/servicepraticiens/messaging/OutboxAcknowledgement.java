package com.medrdv.servicepraticiens.messaging;


import com.medrdv.servicepraticiens.repository.messaging.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Instant;
@Service
public class OutboxAcknowledgement {
    private final OutboxEventRepository repository;
    public OutboxAcknowledgement(OutboxEventRepository repository) { this.repository=repository; }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void acquitter(Long id) { repository.acquitter(id,Instant.now()); }
}
