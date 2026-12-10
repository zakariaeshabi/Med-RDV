package com.medrdv.servicepraticiens.messaging;


import com.medrdv.contratevent.commun.EnvelopeEvenement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class SagaKafkaConfiguration {
    private static final Logger log = LoggerFactory.getLogger(SagaKafkaConfiguration.class);
    @Bean
    public DefaultErrorHandler sagaErrorHandler() {
        var handler = new DefaultErrorHandler((record, failure) -> {
            Object id = record.value() instanceof EnvelopeEvenement e ? e.eventId() : "illisible";
            log.error("[Saga] Message abandonne apres 3 tentatives topic={} partition={} offset={} eventId={}",
                    record.topic(), record.partition(), record.offset(), id, failure);
        }, new FixedBackOff(1000L, 2L));
        handler.setClassifications(java.util.Map.of(), true);
        return handler;
    }
}
