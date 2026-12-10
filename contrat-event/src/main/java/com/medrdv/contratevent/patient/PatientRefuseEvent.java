package com.medrdv.contratevent.patient;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record PatientRefuseEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous, String motif)
        implements EvenementRendezvous {
    public static PatientRefuseEvent depuis(EnvelopeEvenement source, RendezvousPayload rendezvous, String motif) {
        return new PatientRefuseEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                source.correlationId(), source.eventId(), rendezvous, motif);
    }
}
