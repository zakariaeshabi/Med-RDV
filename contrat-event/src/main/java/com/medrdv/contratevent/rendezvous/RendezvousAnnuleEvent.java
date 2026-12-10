package com.medrdv.contratevent.rendezvous;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record RendezvousAnnuleEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous, String motif)
        implements EvenementRendezvous {
    public static RendezvousAnnuleEvent depuis(EnvelopeEvenement source, RendezvousPayload rendezvous, String motif) {
        return new RendezvousAnnuleEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                source.correlationId(), source.eventId(), rendezvous, motif);
    }
}
