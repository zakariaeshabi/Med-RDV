package com.medrdv.servicepraticiens.messaging;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.type.TypeFactory;
import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.*;
import org.apache.kafka.common.header.Headers;

/** Le topic definit le type : les messages Kafka UI/console n'ont pas d'en-tete Java. */
public final class SagaEventTypes {
    private SagaEventTypes() {}
    public static JavaType resolve(String topic, byte[] data, Headers headers) {
        Class<?> type=switch (topic) {
            case Topics.CREE -> RendezvousCreeEvent.class;
            case Topics.PATIENT_VALIDE -> PatientValideEvent.class;
            case Topics.PATIENT_REFUSE -> PatientRefuseEvent.class;
            case Topics.CRENEAU_RESERVE -> CreneauReserveEvent.class;
            case Topics.CRENEAU_REFUSE -> CreneauRefuseEvent.class;
            case Topics.CONFIRME -> RendezvousConfirmeEvent.class;
            case Topics.ANNULE -> RendezvousAnnuleEvent.class;
            default -> throw new IllegalArgumentException("Topic saga inconnu : "+topic);
        };
        return TypeFactory.defaultInstance().constructType(type);
    }
}
