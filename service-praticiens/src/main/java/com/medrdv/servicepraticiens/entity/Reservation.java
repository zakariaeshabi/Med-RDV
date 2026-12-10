package com.medrdv.servicepraticiens.entity;


import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="reservation", uniqueConstraints={
    @UniqueConstraint(name="uk_reservation_rendezvous",columnNames="rendezvous_id"),
    @UniqueConstraint(name="uk_creneau_actif",columnNames={"praticien_actif_id","date_heure"}),
    @UniqueConstraint(name="uk_patient_actif",columnNames={"patient_actif_id","date_heure"})})
public class Reservation {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="rendezvous_id",nullable=false) private Long rendezvousId;
    @Column(nullable=false) private Long praticienId;
    @Column(nullable=false) private Long patientId;
    @Column(name="date_heure",nullable=false) private LocalDateTime dateHeure;
    @Column(name="praticien_actif_id") private Long praticienActifId;
    @Column(name="patient_actif_id") private Long patientActifId;
    @Column(nullable=false) private String statut;
    private String nomPraticien;
    private String correlationId;
    protected Reservation() {}
    public Reservation(Long rdv,Long praticien,Long patient,LocalDateTime date,String nom,String correlation) {
        rendezvousId=rdv;praticienId=praticien;patientId=patient;dateHeure=date;
        praticienActifId=praticien;patientActifId=patient;statut="ACQUISE";nomPraticien=nom;correlationId=correlation;
    }
    public void liberer() { statut="LIBEREE";praticienActifId=null;patientActifId=null; }
    public Long getId() { return id; }
    public Long getRendezvousId() { return rendezvousId; }
    public Long getPraticienId() { return praticienId; }
    public Long getPatientId() { return patientId; }
    public LocalDateTime getDateHeure() { return dateHeure; }
    public String getStatut() { return statut; }
    public String getNomPraticien() { return nomPraticien; }
    public String getCorrelationId() { return correlationId; }
}
