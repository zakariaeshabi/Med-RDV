package com.medrdv.servicepraticiens.messaging;


import com.medrdv.servicepraticiens.entity.messaging.ProcessedEvent;
import com.medrdv.servicepraticiens.repository.messaging.ProcessedEventRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.UUID;
@Service
public class Inbox {
    private static final Logger log=LoggerFactory.getLogger(Inbox.class);
    private final ProcessedEventRepository repository;
    private final EntityManager entities;
    public Inbox(ProcessedEventRepository repository,EntityManager entities) { this.repository=repository;this.entities=entities; }
    @Transactional(propagation=Propagation.MANDATORY)
    public boolean marquerTraite(UUID eventId) {
        if (repository.existsById(eventId)) { log.info("[Inbox] Deja traite eventId={}",eventId);return false; }
        // persist impose un INSERT : une course concurrente echoue sur la cle unique.
        entities.persist(new ProcessedEvent(eventId));
        entities.flush();
        return true;
    }
}
