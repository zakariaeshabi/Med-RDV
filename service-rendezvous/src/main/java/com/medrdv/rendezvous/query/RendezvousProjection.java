package com.medrdv.rendezvous.query;


import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.RendezvousAnnuleEvent;
import com.medrdv.rendezvous.query.entity.*;
import com.medrdv.rendezvous.query.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
public class RendezvousProjection {
    private final RendezvousVueRepository vues;
    private final PraticienRendezvousVueRepository praticiens;
    public RendezvousProjection(RendezvousVueRepository vues,PraticienRendezvousVueRepository praticiens) { this.vues=vues;this.praticiens=praticiens; }
    @Transactional(propagation=Propagation.MANDATORY)
    public void naissance(RendezvousPayload r) {
        vues.save(new RendezvousVue(r));praticiens.save(new PraticienRendezvousVue(r.id(),r.praticienId()));
    }
    @Transactional
    public void appliquer(String topic,EvenementRendezvous e) {
        e.verifier();
        String cible=switch(topic) {
            case Topics.PATIENT_VALIDE->"EN_ATTENTE_STOCK";
            case Topics.CRENEAU_RESERVE->"CONFIRMEE";
            case Topics.PATIENT_REFUSE,Topics.CRENEAU_REFUSE,Topics.ANNULE->"ANNULEE";
            default->throw new IllegalArgumentException("Topic non projete "+topic);
        };
        var r=e.rendezvous();
        var vue=vues.verrouiller(r.id()).orElseGet(()->new RendezvousVue(r));
        // Le topic donne l'etat cible ; le rang protege aussi les nouveaux eventId tardifs.
        if(RendezvousVue.rang(cible)<RendezvousVue.rang(vue.getStatut())) { return; }
        String motif=e instanceof PatientRefuseEvent f?f.motif():e instanceof CreneauRefuseEvent f?f.motif():e instanceof RendezvousAnnuleEvent f?f.motif():null;
        vue.appliquer(r,cible,motif);vues.save(vue);
        var praticien=praticiens.findById(r.id()).orElseGet(()->new PraticienRendezvousVue(r.id(),r.praticienId()));
        praticien.enrichir(r.praticien());praticiens.save(praticien);
    }
}
