package com.medrdv.servicepraticiens.messaging;


import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.patient.PatientValideEvent;
import com.medrdv.contratevent.rendezvous.RendezvousAnnuleEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PraticienSagaConsumer {
    private final ReservationService service;
    public PraticienSagaConsumer(ReservationService service) { this.service=service; }
    @KafkaListener(topics=Topics.PATIENT_VALIDE)
    public void patientValide(PatientValideEvent e) { service.reserver(e); }
    @KafkaListener(topics=Topics.ANNULE)
    public void annule(RendezvousAnnuleEvent e) { service.liberer(e); }
}
