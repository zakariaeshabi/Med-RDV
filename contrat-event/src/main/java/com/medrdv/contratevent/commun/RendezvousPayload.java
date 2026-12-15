package com.medrdv.contratevent.commun;


import java.time.Instant;
import java.time.LocalDateTime;
/** Contrat additif : les anciens JSON et le constructeur V8 restent acceptes. */
public record RendezvousPayload(Long id,Long patientId,Long praticienId,String emailPatient,
        Instant dateCreation,LocalDateTime dateHeure,String statut,Long reservationId,String nomPraticien,
        PatientSnapshot patient,PraticienSnapshot praticien) {
    public RendezvousPayload(Long id,Long patientId,Long praticienId,String emailPatient,Instant dateCreation,
            LocalDateTime dateHeure,String statut,Long reservationId,String nomPraticien) {
        this(id,patientId,praticienId,emailPatient,dateCreation,dateHeure,statut,reservationId,nomPraticien,null,null);
    }
    public RendezvousPayload avecEmailPatient(String email) {
        return new RendezvousPayload(id,patientId,praticienId,email,dateCreation,dateHeure,statut,reservationId,nomPraticien,patient,praticien);
    }
    public RendezvousPayload avecReservation(Long reservation,String nom) {
        return new RendezvousPayload(id,patientId,praticienId,emailPatient,dateCreation,dateHeure,statut,reservation,nom,patient,praticien);
    }
    public RendezvousPayload avecStatut(String cible) {
        return new RendezvousPayload(id,patientId,praticienId,emailPatient,dateCreation,dateHeure,cible,reservationId,nomPraticien,patient,praticien);
    }
    public RendezvousPayload avecPatient(PatientSnapshot p) {
        return new RendezvousPayload(id,patientId,praticienId,p==null?emailPatient:p.email(),dateCreation,dateHeure,statut,reservationId,nomPraticien,p,praticien);
    }
    public RendezvousPayload avecPraticien(PraticienSnapshot p) {
        return new RendezvousPayload(id,patientId,praticienId,emailPatient,dateCreation,dateHeure,statut,reservationId,
                p==null?nomPraticien:p.prenom()+" "+p.nom(),patient,p);
    }
}
