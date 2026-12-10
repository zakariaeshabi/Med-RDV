package com.medrdv.contratevent.patient;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record PatientValideEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous)
        implements EvenementRendezvous {
    public static PatientValideEvent depuis(EnvelopeEvenement source, RendezvousPayload rendezvous) {
        return new PatientValideEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                source.correlationId(), source.eventId(), rendezvous);
    }
}
