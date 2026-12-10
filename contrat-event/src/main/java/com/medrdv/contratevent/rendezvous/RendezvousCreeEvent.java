package com.medrdv.contratevent.rendezvous;


import com.medrdv.contratevent.commun.*;
import java.util.UUID;

public record RendezvousCreeEvent(UUID eventId, int eventVersion, String occurredAt,
        String correlationId, UUID causationId, RendezvousPayload rendezvous)
        implements EvenementRendezvous {
    public static RendezvousCreeEvent creer(String correlationId, RendezvousPayload rendezvous) {
        return new RendezvousCreeEvent(EnvelopeEvenement.occurrence(), 1, EnvelopeEvenement.maintenant(),
                correlationId, null, rendezvous);
    }
}
