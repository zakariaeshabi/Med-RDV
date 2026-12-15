package com.medrdv.rendezvous.messaging;


import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.*;
import com.medrdv.rendezvous.entity.StatutRendezvous;
import com.medrdv.rendezvous.repository.RendezvousRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import static com.medrdv.rendezvous.entity.StatutRendezvous.*;

@org.springframework.stereotype.Service
public class RendezvousSagaService {
    private static final Logger log=LoggerFactory.getLogger(RendezvousSagaService.class);
    private final Inbox inbox;
    private final RendezvousRepository repository;
    private final SagaPublisher publisher;
    private final RendezvousMapper mapper;
    public RendezvousSagaService(Inbox inbox,RendezvousRepository repository, SagaPublisher publisher, RendezvousMapper mapper) {
        this.inbox=inbox;
        this.repository=repository; this.publisher=publisher; this.mapper=mapper;
    }
    @Transactional
    public void patientValide(PatientValideEvent e) {
        transition(e, List.of(EN_ATTENTE_CLIENT), EN_ATTENTE_STOCK, null);
    }
    @Transactional
    public void patientRefuse(PatientRefuseEvent e) {
        if (transition(e, List.of(EN_ATTENTE_CLIENT), ANNULEE, e.motif())) { annuler(e,e.motif()); }
    }
    @Transactional
    public void creneauReserve(CreneauReserveEvent e) {
        if (transition(e,List.of(EN_ATTENTE_CLIENT,EN_ATTENTE_STOCK),CONFIRMEE,null)) {
            publisher.apresCommit(Topics.CONFIRME,RendezvousConfirmeEvent.depuis(e,snapshot(e)));
        }
    }
    @Transactional
    public void creneauRefuse(CreneauRefuseEvent e) {
        if (transition(e,List.of(EN_ATTENTE_CLIENT,EN_ATTENTE_STOCK),ANNULEE,e.motif())) { annuler(e,e.motif()); }
    }
    @Transactional
    public void annule(RendezvousAnnuleEvent e) {
        // Ne jamais republier ce fait : cela creerait une boucle.
        transition(e,List.of(EN_ATTENTE_STOCK,CONFIRMEE),ANNULEE,e.motif());
    }
    private void annuler(EvenementRendezvous e,String motif) {
        publisher.apresCommit(Topics.ANNULE,RendezvousAnnuleEvent.depuis(e,snapshot(e),motif));
    }
    private RendezvousPayload snapshot(EvenementRendezvous e) {
        return mapper.toPayload(repository.findById(e.rendezvous().id()).orElseThrow())
                .avecPatient(e.rendezvous().patient()).avecPraticien(e.rendezvous().praticien());
    }
    private boolean transition(EvenementRendezvous e,List<StatutRendezvous> sources,StatutRendezvous cible,String motif) {
        e.verifier();
        if (!inbox.marquerTraite(e.eventId())) { return false; }
        var r=e.rendezvous();
        int lignes=repository.transition(r.id(),e.correlationId(),r.patientId(),r.praticienId(),r.dateHeure(),
                sources,cible,r.emailPatient(),r.reservationId(),r.nomPraticien(),motif);
        if (lignes==0) { log.info("[Saga] Rejeu ou fait tardif ignore eventId={} rendezvousId={}",e.eventId(),r.id()); }
        return lignes==1;
    }
}
