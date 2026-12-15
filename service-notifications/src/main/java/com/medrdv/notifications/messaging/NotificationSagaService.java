package com.medrdv.notifications.messaging;


import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.rendezvous.RendezvousConfirmeEvent;
import com.medrdv.notifications.dto.NotificationEmailDto;
import com.medrdv.notifications.service.NotificationService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@org.springframework.stereotype.Service
public class NotificationSagaService {
    private final Inbox inbox;
    private final NotificationService service;
    private final Validator validator;
    public NotificationSagaService(Inbox inbox,NotificationService service,Validator validator) {
        this.inbox=inbox;
        this.service=service; this.validator=validator;
    }
    @org.springframework.transaction.annotation.Transactional
    public void confirme(RendezvousConfirmeEvent e) {
        e.verifier();
        if (!inbox.marquerTraite(e.eventId())) { return; }
        var r=e.rendezvous();
        var mail=new NotificationEmailDto(r.emailPatient(),"Med-RDV - Rendez-vous n° "+r.id()+" confirme",
                "Votre rendez-vous n° "+r.id()+" avec "+r.nomPraticien()+" est confirme pour le "+r.dateHeure()+".");
        var violations=validator.validate(mail);
        if (!violations.isEmpty()) { throw new ConstraintViolationException(violations); }
        service.envoyerEmail(mail);
    }
}
