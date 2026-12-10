package com.medrdv.contratevent.praticien;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record CreneauRefuseEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous, String motif)
        implements EvenementRendezvous {
    public static CreneauRefuseEvent depuis(EnvelopeEvenement source, RendezvousPayload rendezvous, String motif) {
        return new CreneauRefuseEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                source.correlationId(), source.eventId(), rendezvous, motif);
    }
}
