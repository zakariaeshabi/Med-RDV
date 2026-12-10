package com.medrdv.contratevent.praticien;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record CreneauReserveEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous)
        implements EvenementRendezvous {
    public static CreneauReserveEvent depuis(EnvelopeEvenement source, RendezvousPayload rendezvous) {
        return new CreneauReserveEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                source.correlationId(), source.eventId(), rendezvous);
    }
}
