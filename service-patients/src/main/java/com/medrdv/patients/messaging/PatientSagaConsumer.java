package com.medrdv.patients.messaging;


import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.rendezvous.RendezvousCreeEvent;
import com.medrdv.contratevent.patient.*;
import com.medrdv.patients.repository.PatientRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PatientSagaConsumer {
    private final PatientRepository patients;
    private final SagaPublisher publisher;
    public PatientSagaConsumer(PatientRepository patients,SagaPublisher publisher) {
        this.patients=patients; this.publisher=publisher;
    }
    @KafkaListener(topics=Topics.CREE) @Transactional(readOnly=true)
    public void cree(RendezvousCreeEvent e) {
        e.verifier();
        var patient=patients.findById(e.rendezvous().patientId());
        if (patient.isEmpty() || !patient.get().isActif()) {
            publisher.apresCommit(Topics.PATIENT_REFUSE,PatientRefuseEvent.depuis(e,e.rendezvous(),
                    patient.isEmpty()?"Patient introuvable":"Patient inactif"));
        } else {
            var snapshot=e.rendezvous().avecEmailPatient(patient.get().getEmail());
            publisher.apresCommit(Topics.PATIENT_VALIDE,PatientValideEvent.depuis(e,snapshot));
        }
    }
}
