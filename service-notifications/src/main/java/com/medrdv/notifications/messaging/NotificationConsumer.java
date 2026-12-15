package com.medrdv.notifications.messaging;

import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class NotificationConsumer {
    private final NotificationSagaService service;
    public NotificationConsumer(NotificationSagaService service) { this.service=service; }
    @KafkaListener(topics=Topics.CONFIRME)
    public void confirme(RendezvousConfirmeEvent e) { service.confirme(e); }
}
