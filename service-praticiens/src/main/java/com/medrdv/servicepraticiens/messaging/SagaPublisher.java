package com.medrdv.servicepraticiens.messaging;


import com.medrdv.contratevent.commun.EvenementRendezvous;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class SagaPublisher {
    private static final Logger log = LoggerFactory.getLogger(SagaPublisher.class);
    private final KafkaTemplate<String, Object> kafka;
    public SagaPublisher(KafkaTemplate<String, Object> kafka) { this.kafka = kafka; }
    public void apresCommit(String topic, EvenementRendezvous event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Publication apresCommit hors transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { envoyer(topic, event); }
        });
    }
    public void envoyer(String topic, EvenementRendezvous event) {
        try {
            kafka.send(topic, event.rendezvous().id().toString(), event).whenComplete((result, failure) -> {
                if (failure != null) {
                    log.error("[Saga] Publication perdue topic={} eventId={} correlationId={}",
                            topic, event.eventId(), event.correlationId(), failure);
                } else {
                    log.info("[Saga] Fait publie topic={} partition={} offset={} eventId={} causationId={}",
                            topic, result.getRecordMetadata().partition(), result.getRecordMetadata().offset(),
                            event.eventId(), event.causationId());
                }
            });
        } catch (RuntimeException failure) {
            // Fenetre commit/envoi volontaire du TP : le POST reste accepte, sans outbox.
            log.error("[Saga] Publication perdue topic={} eventId={} correlationId={}",
                    topic, event.eventId(), event.correlationId(), failure);
        }
    }
}
