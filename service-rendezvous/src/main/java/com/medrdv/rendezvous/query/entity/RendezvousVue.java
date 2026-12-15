package com.medrdv.rendezvous.query.entity;


import jakarta.persistence.*;
import com.medrdv.contratevent.commun.RendezvousPayload;
import java.time.*;
@Entity @Table(name="rendezvous_vue")
public class RendezvousVue {
    @Id private Long id;
    private Long patientId;
    private Long praticienId;
    private LocalDateTime dateHeure;
    private Instant dateCreation;
    private String statut;
    private String motif;
    private String emailPatient;
    private String nomPatient;
    private String prenomPatient;
    private Boolean patientActif;
    private Long reservationId;
    protected RendezvousVue() {}
    public RendezvousVue(RendezvousPayload r) {
        id=r.id();patientId=r.patientId();praticienId=r.praticienId();dateHeure=r.dateHeure();dateCreation=r.dateCreation();statut="EN_ATTENTE_CLIENT";
    }
    public static int rang(String statut) {
        return switch(statut) { case "EN_ATTENTE_CLIENT"->0;case "EN_ATTENTE_STOCK"->1;case "CONFIRMEE"->2;case "ANNULEE"->3;default->throw new IllegalArgumentException("Statut inconnu "+statut); };
    }
    public void appliquer(RendezvousPayload r,String cible,String raison) {
        statut=cible;motif=raison;
        if(r.emailPatient()!=null) { emailPatient=r.emailPatient(); }
        if(r.reservationId()!=null) { reservationId=r.reservationId(); }
        if(r.patient()!=null) { nomPatient=r.patient().nom();prenomPatient=r.patient().prenom();emailPatient=r.patient().email();patientActif=r.patient().actif(); }
    }
    public Long getId() { return id; }
    public Long getPatientId() { return patientId; }
    public Long getPraticienId() { return praticienId; }
    public LocalDateTime getDateHeure() { return dateHeure; }
    public String getStatut() { return statut; }
    public String getMotif() { return motif; }
    public String getEmailPatient() { return emailPatient; }
    public String getNomPatient() { return nomPatient; }
    public String getPrenomPatient() { return prenomPatient; }
    public Boolean getPatientActif() { return patientActif; }
    public Long getReservationId() { return reservationId; }
}
