package com.medrdv.patients.messaging;

import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class PatientSagaConsumer {
    private final PatientSagaService service;
    public PatientSagaConsumer(PatientSagaService service) { this.service=service; }
    @KafkaListener(topics=Topics.CREE)
    public void cree(RendezvousCreeEvent e) { service.cree(e); }
}
