package com.medrdv.servicepraticiens.messaging;


import com.medrdv.servicepraticiens.entity.messaging.OutboxEvent;
import com.medrdv.servicepraticiens.repository.messaging.OutboxEventRepository;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import java.time.Instant;
@Component
public class OutboxRelay {
    private static final Logger log=LoggerFactory.getLogger(OutboxRelay.class);
    private final OutboxEventRepository repository;
    private final KafkaTemplate<String,String> kafka;
    private final OutboxAcknowledgement acknowledgement;
    private final long minAge;
    private final boolean enabled;
    public OutboxRelay(OutboxEventRepository repository,KafkaTemplate<String,String> kafka,
            OutboxAcknowledgement acknowledgement,@Value("${app.outbox.min-age-ms:15000}") long minAge,
            @Value("${app.outbox.enabled:true}") boolean enabled) {
        this.repository=repository;this.kafka=kafka;this.acknowledgement=acknowledgement;this.minAge=minAge;this.enabled=enabled;
    }
    @Scheduled(fixedDelayString="${app.outbox.relay-delay-ms:10000}")
    public void reprendre() {
        if (!enabled) { return; }
        for (var e:repository.findTop100ByStatutAndCreeLeBeforeOrderById(0,Instant.now().minusMillis(minAge))) { envoyer(e); }
    }
    public void envoyer(OutboxEvent e) {
        Long id=e.getId();
        try {
            // Aucun nouvel encodage : la chaine en base est exactement la valeur Kafka.
            kafka.send(e.getTopic(),e.getClePartition(),e.getPayload()).whenComplete((result,failure)->{
                if (failure!=null) { log.warn("[Outbox] Envoi differe id={} eventId={} topic={}",id,e.getEventId(),e.getTopic(),failure);return; }
                try { acknowledgement.acquitter(id); }
                catch (RuntimeException ex) { log.error("[Outbox] Ack non persiste, ligne reprise id={}",id,ex); }
            });
        } catch (RuntimeException ex) { log.warn("[Outbox] Envoi differe id={} eventId={} topic={}",id,e.getEventId(),e.getTopic(),ex); }
    }
}
@Configuration
@EnableScheduling
class OutboxScheduling {}
