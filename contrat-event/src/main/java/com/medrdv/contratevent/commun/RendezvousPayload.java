package com.medrdv.contratevent.commun;


import java.time.Instant;
import java.time.LocalDateTime;

/** Snapshot immuable : chaque service enrichit uniquement ses propres donnees. */
public record RendezvousPayload(Long id, Long patientId, Long praticienId,
        String emailPatient, Instant dateCreation, LocalDateTime dateHeure,
        String statut, Long reservationId, String nomPraticien) {
    public RendezvousPayload avecEmailPatient(String email) {
        return new RendezvousPayload(id, patientId, praticienId, email, dateCreation,
                dateHeure, statut, reservationId, nomPraticien);
    }
    public RendezvousPayload avecReservation(Long reservation, String nom) {
        return new RendezvousPayload(id, patientId, praticienId, emailPatient, dateCreation,
                dateHeure, statut, reservation, nom);
    }
    public RendezvousPayload avecStatut(String nouveauStatut) {
        return new RendezvousPayload(id, patientId, praticienId, emailPatient, dateCreation,
                dateHeure, nouveauStatut, reservationId, nomPraticien);
    }
}
