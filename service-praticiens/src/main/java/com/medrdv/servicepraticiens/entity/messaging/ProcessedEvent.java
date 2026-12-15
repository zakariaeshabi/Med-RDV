package com.medrdv.servicepraticiens.entity.messaging;


import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="processed_event")
public class ProcessedEvent {
    @Id @Column(name="event_id",nullable=false) private UUID eventId;
    @Column(name="traite_le",nullable=false) private Instant traiteLe;
    protected ProcessedEvent() {}
    public ProcessedEvent(UUID id) { eventId=id;traiteLe=Instant.now(); }
}
