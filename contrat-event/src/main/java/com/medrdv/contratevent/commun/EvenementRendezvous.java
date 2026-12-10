package com.medrdv.contratevent.commun;


public interface EvenementRendezvous extends EnvelopeEvenement {
    RendezvousPayload rendezvous();
    default void verifier() {
        if (eventVersion() != 1 || eventId() == null || correlationId() == null
                || correlationId().isBlank() || rendezvous() == null || rendezvous().id() == null
                || rendezvous().patientId() == null || rendezvous().praticienId() == null
                || rendezvous().dateHeure() == null) {
            throw new IllegalArgumentException("Enveloppe ou payload invalide");
        }
        java.time.Instant.parse(occurredAt());
    }
}
