package com.medrdv.rendezvous.entity;


import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "rendezvous")
public class Rendezvous {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "patient_id", nullable = false) private Long patientId;
    @Column(name = "praticien_id", nullable = false) private Long praticienId;
    @Column(name = "date_heure", nullable = false) private LocalDateTime dateHeure;
    @Column(nullable = false, unique = true, length = 255) private String idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30)
    private StatutRendezvous statut;
    private Instant dateCreation;
    private String emailPatient;
    private Long reservationId;
    private String nomPraticien;
    private String motif;
    protected Rendezvous() {}
    public Rendezvous(Long patientId, Long praticienId, LocalDateTime dateHeure, String idempotencyKey) {
        this.patientId=patientId; this.praticienId=praticienId; this.dateHeure=dateHeure;
        this.idempotencyKey=idempotencyKey; this.dateCreation=Instant.now();
        this.statut=StatutRendezvous.EN_ATTENTE_CLIENT;
    }
    public Long getId() { return id; }
    public Long getPatientId() { return patientId; }
    public Long getPraticienId() { return praticienId; }
    public LocalDateTime getDateHeure() { return dateHeure; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public StatutRendezvous getStatut() { return statut; }
    public Instant getDateCreation() { return dateCreation; }
    public String getEmailPatient() { return emailPatient; }
    public Long getReservationId() { return reservationId; }
    public String getNomPraticien() { return nomPraticien; }
    public String getMotif() { return motif; }
}
