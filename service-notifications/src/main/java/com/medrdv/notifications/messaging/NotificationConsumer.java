package com.medrdv.notifications.messaging;


import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.rendezvous.RendezvousConfirmeEvent;
import com.medrdv.notifications.dto.NotificationEmailDto;
import com.medrdv.notifications.service.NotificationService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationConsumer {
    private final NotificationService service;
    private final Validator validator;
    public NotificationConsumer(NotificationService service,Validator validator) {
        this.service=service; this.validator=validator;
    }
    @KafkaListener(topics=Topics.CONFIRME)
    public void confirme(RendezvousConfirmeEvent e) {
        e.verifier();
        var r=e.rendezvous();
        var mail=new NotificationEmailDto(r.emailPatient(),"Med-RDV - Rendez-vous n° "+r.id()+" confirme",
                "Votre rendez-vous n° "+r.id()+" avec "+r.nomPraticien()+" est confirme pour le "+r.dateHeure()+".");
        var violations=validator.validate(mail);
        if (!violations.isEmpty()) { throw new ConstraintViolationException(violations); }
        service.envoyerEmail(mail);
    }
}
