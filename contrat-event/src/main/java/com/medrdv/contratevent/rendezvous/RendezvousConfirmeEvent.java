package com.medrdv.contratevent.rendezvous;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record RendezvousConfirmeEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous)
        implements EvenementRendezvous {
    public static RendezvousConfirmeEvent depuis(EnvelopeEvenement source, RendezvousPayload rendezvous) {
        return new RendezvousConfirmeEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                source.correlationId(), source.eventId(), rendezvous);
    }
}
