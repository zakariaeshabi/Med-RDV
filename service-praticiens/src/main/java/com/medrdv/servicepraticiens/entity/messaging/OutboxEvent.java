package com.medrdv.servicepraticiens.entity.messaging;


import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name="outbox_event",indexes=@Index(name="ix_outbox_pending_age",columnList="statut,cree_le"))
public class OutboxEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="event_id",nullable=false,unique=true) private UUID eventId;
    @Column(name="cle_partition",nullable=false) private String clePartition;
    @Column(nullable=false) private String topic;
    @Lob @Column(nullable=false) private String payload;
    @Column(nullable=false) private int statut;
    @Column(name="cree_le",nullable=false) private Instant creeLe;
    @Column(name="envoye_le") private Instant envoyeLe;
    protected OutboxEvent() {}
    public OutboxEvent(UUID eventId,String key,String topic,String payload) {
        this.eventId=eventId;clePartition=key;this.topic=topic;this.payload=payload;creeLe=Instant.now();statut=0;
    }
    public Long getId() { return id; }
    public UUID getEventId() { return eventId; }
    public String getClePartition() { return clePartition; }
    public String getTopic() { return topic; }
    public String getPayload() { return payload; }
    public int getStatut() { return statut; }
    public Instant getCreeLe() { return creeLe; }
    public Instant getEnvoyeLe() { return envoyeLe; }
}
