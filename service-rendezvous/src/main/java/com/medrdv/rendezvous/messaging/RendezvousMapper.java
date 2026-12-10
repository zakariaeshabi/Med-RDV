package com.medrdv.rendezvous.messaging;


import com.medrdv.contratevent.commun.RendezvousPayload;
import com.medrdv.rendezvous.entity.Rendezvous;
import org.springframework.stereotype.Component;

/** Unique conversion entite -> snapshot dans tout le projet. */
@Component
public class RendezvousMapper {
    public RendezvousPayload toPayload(Rendezvous r) {
        return new RendezvousPayload(r.getId(), r.getPatientId(), r.getPraticienId(),
                r.getEmailPatient(), r.getDateCreation(), r.getDateHeure(), r.getStatut().name(),
                r.getReservationId(), r.getNomPraticien());
    }
}
