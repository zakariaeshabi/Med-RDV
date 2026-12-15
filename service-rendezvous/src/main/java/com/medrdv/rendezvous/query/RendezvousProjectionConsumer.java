package com.medrdv.rendezvous.query;


import com.medrdv.contratevent.commun.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class RendezvousProjectionConsumer {
    private final RendezvousProjection projection;
    public RendezvousProjectionConsumer(RendezvousProjection projection) { this.projection=projection; }
    @KafkaListener(topics={Topics.PATIENT_VALIDE,Topics.PATIENT_REFUSE,Topics.CRENEAU_RESERVE,Topics.CRENEAU_REFUSE,Topics.ANNULE},
            groupId="${app.cqrs.group-id:service-rendezvous-projection}")
    public void recevoir(ConsumerRecord<String,Object> record) { projection.appliquer(record.topic(),(EvenementRendezvous)record.value()); }
}
