package com.medrdv.contratevent.commun;


import java.time.Instant;
import java.util.UUID;

public interface EnvelopeEvenement {
    UUID eventId();
    int eventVersion();
    String occurredAt();
    String correlationId();
    UUID causationId();
    static UUID occurrence() { return UUID.randomUUID(); }
    static String maintenant() { return Instant.now().toString(); }
}
