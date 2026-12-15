package com.medrdv.servicepraticiens.messaging;


import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.patient.PatientValideEvent;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.RendezvousAnnuleEvent;
import com.medrdv.servicepraticiens.repository.*;
import com.medrdv.servicepraticiens.entity.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {
    private final Inbox inbox;
    private final PraticienRepository praticiens;
    private final ReservationRepository reservations;
    private final AnnulationRepository annulations;
    private final SagaPublisher publisher;
    public ReservationService(Inbox inbox,PraticienRepository praticiens,ReservationRepository reservations,
                              AnnulationRepository annulations,SagaPublisher publisher) {
        this.inbox=inbox;this.praticiens=praticiens;this.reservations=reservations;this.annulations=annulations;this.publisher=publisher;
    }
    @Transactional
    public void reserver(PatientValideEvent e) {
        e.verifier();
        if (!inbox.marquerTraite(e.eventId())) { return; }
        var r=e.rendezvous();
        // Un seul verrou de praticien serialise acquisition et compensation du creneau.
        var praticien=praticiens.verrouiller(r.praticienId());
        if (annulations.existsById(r.id())) { return; }
        var existante=reservations.findByRendezvousId(r.id());
        if (existante.isPresent()) { return; } // unicite persistante, meme apres redemarrage
        var enriched=r.avecPraticien(praticien.map(p->new PraticienSnapshot(p.getId(),p.getNom(),p.getPrenom(),p.getSpecialite(),p.isActif())).orElse(null));
        String motif=null;
        if (praticien.isEmpty()) { motif="Praticien introuvable"; }
        else if (!praticien.get().isActif()) { motif="Praticien inactif"; }
        else if (reservations.existsByPraticienActifIdAndDateHeure(r.praticienId(),r.dateHeure())) { motif="Creneau indisponible"; }
        else if (reservations.existsByPatientActifIdAndDateHeure(r.patientId(),r.dateHeure())) { motif="Patient deja reserve sur ce creneau"; }
        if (motif!=null) {
            publisher.apresCommit(Topics.CRENEAU_REFUSE,CreneauRefuseEvent.depuis(e,enriched,motif));
            return;
        }
        var p=praticien.orElseThrow();
        var reservation=reservations.saveAndFlush(new Reservation(r.id(),r.praticienId(),r.patientId(),r.dateHeure(),
                p.getPrenom()+" "+p.getNom(),e.correlationId()));
        var snapshot=enriched.avecReservation(reservation.getId(),reservation.getNomPraticien());
        publisher.apresCommit(Topics.CRENEAU_RESERVE,CreneauReserveEvent.depuis(e,snapshot));
    }
    @Transactional
    public void liberer(RendezvousAnnuleEvent e) {
        e.verifier();
        if (!inbox.marquerTraite(e.eventId())) { return; }
        var r=e.rendezvous();
        praticiens.verrouiller(r.praticienId());
        var reservation=reservations.findByRendezvousId(r.id());
        if (reservation.isPresent()) {
            var actuelle=reservation.get();
            if (!actuelle.getCorrelationId().equals(e.correlationId())) {
                throw new IllegalArgumentException("Correlation differente pour cette reservation");
            }
            if ("ACQUISE".equals(actuelle.getStatut())) { actuelle.liberer(); }
        }
        if (!annulations.existsById(r.id())) { annulations.save(new AnnulationRendezvous(r.id())); }
    }
}
