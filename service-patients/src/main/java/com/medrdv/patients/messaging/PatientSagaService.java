package com.medrdv.patients.messaging;


import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.rendezvous.RendezvousCreeEvent;
import com.medrdv.contratevent.patient.*;
import com.medrdv.patients.repository.PatientRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@org.springframework.stereotype.Service
public class PatientSagaService {
    private final Inbox inbox;
    private final PatientRepository patients;
    private final SagaPublisher publisher;
    public PatientSagaService(Inbox inbox,PatientRepository patients,SagaPublisher publisher) {
        this.inbox=inbox;
        this.patients=patients; this.publisher=publisher;
    }
    @Transactional
    public void cree(RendezvousCreeEvent e) {
        e.verifier();
        if (!inbox.marquerTraite(e.eventId())) { return; }
        var patient=patients.findById(e.rendezvous().patientId());
        if (patient.isEmpty() || !patient.get().isActif()) {
            publisher.apresCommit(Topics.PATIENT_REFUSE,PatientRefuseEvent.depuis(e,e.rendezvous(),
                    patient.isEmpty()?"Patient introuvable":"Patient inactif"));
        } else {
            var p=patient.get();
            var snapshot=e.rendezvous().avecPatient(new com.medrdv.contratevent.commun.PatientSnapshot(
                    p.getId(),p.getNom(),p.getPrenom(),p.getEmail(),p.isActif()));
            publisher.apresCommit(Topics.PATIENT_VALIDE,PatientValideEvent.depuis(e,snapshot));
        }
    }
}
