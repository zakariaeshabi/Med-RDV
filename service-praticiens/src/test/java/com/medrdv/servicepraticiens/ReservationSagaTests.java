package com.medrdv.servicepraticiens;

import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.patient.PatientValideEvent;
import com.medrdv.contratevent.rendezvous.*;
import com.medrdv.servicepraticiens.entity.Praticien;
import com.medrdv.servicepraticiens.messaging.*;
import com.medrdv.servicepraticiens.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="spring.config.location=classpath:/application-test.properties")
class ReservationSagaTests {
    @Autowired ReservationService service;
    @Autowired PraticienRepository praticiens;
    @Autowired ReservationRepository reservations;
    @Autowired AnnulationRepository annulations;
    @MockitoBean SagaPublisher publisher;
    Long praticien;
    final LocalDateTime date=LocalDateTime.of(2099,1,10,10,0);
    @BeforeEach void preparer() {
        reservations.deleteAll();annulations.deleteAll();praticiens.deleteAll();
        praticien=praticiens.save(new Praticien("Test","Docteur","Generaliste",true)).getId();
    }
    PatientValideEvent valide(long id,long patient) {
        var payload=new RendezvousPayload(id,patient,praticien,"patient@example.test",Instant.now(),date,
                "EN_ATTENTE_CLIENT",null,null);
        return PatientValideEvent.depuis(RendezvousCreeEvent.creer("test-"+id,payload),payload);
    }
    @Test void rejeuEtCompensationLiberentUneSeuleFoisEtPermettentUneNouvelleReservation() {
        var e=valide(1,1);service.reserver(e);service.reserver(e);
        assertThat(reservations.count()).isEqualTo(1);
        verify(publisher,times(1)).apresCommit(eq(Topics.CRENEAU_RESERVE),any());
        var annulation=RendezvousAnnuleEvent.depuis(e,e.rendezvous(),"Test compensation");
        service.liberer(annulation);service.liberer(annulation);service.reserver(e);
        assertThat(reservations.findByRendezvousId(1L).orElseThrow().getStatut()).isEqualTo("LIBEREE");
        assertThat(reservations.existsByPraticienActifIdAndDateHeure(praticien,date)).isFalse();
        service.reserver(valide(2,2));
        assertThat(reservations.findByRendezvousId(2L).orElseThrow().getStatut()).isEqualTo("ACQUISE");
    }
    @Test void annulationAvantValidationInterditUneReservationTardive() {
        var e=valide(3,3);
        service.liberer(RendezvousAnnuleEvent.depuis(e,e.rendezvous(),"Annulation precoce"));
        service.reserver(e);
        assertThat(reservations.count()).isZero();
        verifyNoInteractions(publisher);
    }
    @Test void deuxDemandesConcurrentesNePrennentPasLeMemeCreneau() throws Exception {
        var pool=Executors.newFixedThreadPool(2);
        var depart=new CountDownLatch(1);
        try {
            var un=pool.submit(()->{depart.await();service.reserver(valide(10,10));return true;});
            var deux=pool.submit(()->{depart.await();service.reserver(valide(11,11));return true;});
            depart.countDown();un.get(10,TimeUnit.SECONDS);deux.get(10,TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        assertThat(reservations.count()).isEqualTo(1);
        verify(publisher,times(1)).apresCommit(eq(Topics.CRENEAU_RESERVE),any());
        verify(publisher,times(1)).apresCommit(eq(Topics.CRENEAU_REFUSE),any());
    }
}
