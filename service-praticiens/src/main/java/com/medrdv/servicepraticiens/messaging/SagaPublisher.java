package com.medrdv.servicepraticiens.messaging;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medrdv.contratevent.commun.EvenementRendezvous;
import com.medrdv.servicepraticiens.entity.messaging.OutboxEvent;
import com.medrdv.servicepraticiens.repository.messaging.OutboxEventRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
@Component
public class SagaPublisher {
    private final OutboxEventRepository repository;
    private final ObjectMapper mapper;
    private final OutboxRelay relay;
    public SagaPublisher(OutboxEventRepository repository,ObjectMapper mapper,OutboxRelay relay) {
        this.repository=repository;this.mapper=mapper;this.relay=relay;
    }
    /** Ecriture atomique en outbox, puis tentative immediate apres commit. */
    public void apresCommit(String topic,EvenementRendezvous event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) { throw new IllegalStateException("Outbox hors transaction metier"); }
        final String payload;
        try { payload=mapper.writeValueAsString(event); }
        catch (JsonProcessingException ex) { throw new IllegalArgumentException("Evenement non serialisable",ex); }
        var row=repository.saveAndFlush(new OutboxEvent(event.eventId(),event.rendezvous().id().toString(),topic,payload));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { relay.envoyer(row); }
        });
    }
}
