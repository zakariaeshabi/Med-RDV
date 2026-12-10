package com.medrdv.servicerendezvous;

import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.patient.*;
import com.medrdv.contratevent.praticien.*;
import com.medrdv.contratevent.rendezvous.*;
import com.medrdv.rendezvous.RendezvousApplication;
import com.medrdv.rendezvous.dto.CreateRendezvousRequest;
import com.medrdv.rendezvous.entity.*;
import com.medrdv.rendezvous.feign.ResilientRequests;
import com.medrdv.rendezvous.messaging.*;
import com.medrdv.rendezvous.repository.RendezvousRepository;
import com.medrdv.rendezvous.service.RendezvousService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes=RendezvousApplication.class,
    properties="spring.config.location=classpath:/application-test.properties")
class RendezvousSagaTests {
    @Autowired RendezvousRepository repository;
    @Autowired RendezvousSagaConsumer consumer;
    @Autowired RendezvousService service;
    @Autowired RendezvousMapper mapper;
    @MockitoBean SagaPublisher publisher;
    @MockitoBean ResilientRequests feign;
    @BeforeEach void nettoyer() { repository.deleteAll(); }
    @Test void creationSansFeignEtRejeuHttpSansSecondePublication() {
        var request=new CreateRendezvousRequest(1L,2L,LocalDateTime.of(2099,1,10,10,0));
        var un=service.creer(request,"creation-1");
        var deux=service.creer(request,"creation-1");
        assertThat(un.id()).isEqualTo(deux.id());
        assertThat(un.statut()).isEqualTo("EN_ATTENTE_CLIENT");
        verifyNoInteractions(feign);
        verify(publisher,times(1)).apresCommit(eq(Topics.CREE),any());
    }
    @Test void reservationAvantValidationPuisRejeuxNeRegressentPasLeStatut() {
        var r=repository.saveAndFlush(new Rendezvous(1L,2L,LocalDateTime.of(2099,1,10,10,0),"ordre-1"));
        var root=RendezvousCreeEvent.creer("ordre-1",mapper.toPayload(r));
        var patient=PatientValideEvent.depuis(root,root.rendezvous().avecEmailPatient("test@example.test"));
        var reserve=CreneauReserveEvent.depuis(patient,patient.rendezvous().avecReservation(42L,"Docteur Test"));
        consumer.creneauReserve(reserve);consumer.patientValide(patient);consumer.creneauReserve(reserve);
        var confirme=repository.findById(r.getId()).orElseThrow();
        assertThat(confirme.getStatut()).isEqualTo(StatutRendezvous.CONFIRMEE);
        assertThat(confirme.getEmailPatient()).isEqualTo("test@example.test");
        verify(publisher,times(1)).apresCommit(eq(Topics.CONFIRME),any());
        var annule=RendezvousAnnuleEvent.depuis(reserve,mapper.toPayload(confirme),"Compensation");
        consumer.annule(annule);consumer.annule(annule);consumer.creneauReserve(reserve);
        assertThat(repository.findById(r.getId()).orElseThrow().getStatut()).isEqualTo(StatutRendezvous.ANNULEE);
        verify(publisher,never()).apresCommit(eq(Topics.ANNULE),any());
    }
    @Test void patientRefuseAnnuleSansConfirmation() {
        var r=repository.saveAndFlush(new Rendezvous(3L,2L,LocalDateTime.of(2099,1,10,10,0),"refus-1"));
        var root=RendezvousCreeEvent.creer("refus-1",mapper.toPayload(r));
        var refus=PatientRefuseEvent.depuis(root,root.rendezvous(),"Patient inactif");
        consumer.patientRefuse(refus);consumer.patientRefuse(refus);
        assertThat(repository.findById(r.getId()).orElseThrow().getStatut()).isEqualTo(StatutRendezvous.ANNULEE);
        verify(publisher,times(1)).apresCommit(eq(Topics.ANNULE),any());
        verify(publisher,never()).apresCommit(eq(Topics.CONFIRME),any());
    }
}
