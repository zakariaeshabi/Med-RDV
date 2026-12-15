package com.medrdv.rendezvous.messaging;

import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class RendezvousSagaConsumer {
    private final RendezvousSagaService service;
    public RendezvousSagaConsumer(RendezvousSagaService service) { this.service=service; }
    @KafkaListener(topics=Topics.PATIENT_VALIDE)
    public void patientValide(PatientValideEvent e) { service.patientValide(e); }
    @KafkaListener(topics=Topics.PATIENT_REFUSE)
    public void patientRefuse(PatientRefuseEvent e) { service.patientRefuse(e); }
    @KafkaListener(topics=Topics.CRENEAU_RESERVE)
    public void creneauReserve(CreneauReserveEvent e) { service.creneauReserve(e); }
    @KafkaListener(topics=Topics.CRENEAU_REFUSE)
    public void creneauRefuse(CreneauRefuseEvent e) { service.creneauRefuse(e); }
    @KafkaListener(topics=Topics.ANNULE)
    public void annule(RendezvousAnnuleEvent e) { service.annule(e); }
}
