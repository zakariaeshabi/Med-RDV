package com.medrdv.servicerendezvous;

import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.patient.PatientValideEvent;
import com.medrdv.contratevent.praticien.CreneauReserveEvent;
import com.medrdv.contratevent.rendezvous.*;
import com.medrdv.rendezvous.RendezvousApplication;
import com.medrdv.rendezvous.dto.CreateRendezvousRequest;
import com.medrdv.rendezvous.entity.Rendezvous;
import com.medrdv.rendezvous.repository.RendezvousRepository;
import com.medrdv.rendezvous.repository.messaging.*;
import com.medrdv.rendezvous.query.*;
import com.medrdv.rendezvous.query.repository.*;
import com.medrdv.rendezvous.service.RendezvousService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes=RendezvousApplication.class,properties={
        "spring.config.location=classpath:/application-test.properties","app.outbox.enabled=false"})
class CqrsTests {
    @Autowired RendezvousRepository write;
    @Autowired RendezvousVueRepository views;
    @Autowired PraticienRendezvousVueRepository practitioners;
    @Autowired OutboxEventRepository outbox;
    @Autowired ProcessedEventRepository inbox;
    @Autowired RendezvousService commands;
    @Autowired RendezvousQueryService queries;
    @Autowired RendezvousProjection projection;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean KafkaTemplate<String,String> kafka;

    @BeforeEach void prepare() {
        practitioners.deleteAll();views.deleteAll();outbox.deleteAll();inbox.deleteAll();write.deleteAll();
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(CompletableFuture.completedFuture(null));
    }
    CreneauReserveEvent reserved() {
        var r=new RendezvousPayload(900L,1L,2L,"test@example.test",Instant.now(),LocalDateTime.of(2099,1,1,10,0),
                "EN_ATTENTE_CLIENT",42L,"Docteur Test")
                .avecPatient(new PatientSnapshot(1L,"Patient","Ada","test@example.test",true))
                .avecPraticien(new PraticienSnapshot(2L,"Test","Docteur","Cardiologie",true));
        return CreneauReserveEvent.depuis(RendezvousCreeEvent.creer("cqrs-900",r),r);
    }
    @Test void naissanceCreeLesDeuxVuesDansLePost() {
        var r=commands.creer(new CreateRendezvousRequest(1L,2L,LocalDateTime.of(2099,1,1,10,0)),UUID.randomUUID().toString());
        assertThat(write.existsById(r.id())).isTrue();assertThat(views.existsById(r.id())).isTrue();
        assertThat(practitioners.existsById(r.id())).isTrue();
        assertThat(queries.obtenir(r.id()).statut()).isEqualTo("EN_ATTENTE_CLIENT");
    }
    @Test void rollbackDuPostAnnuleMetierVuesEtOutbox() {
        assertThatThrownBy(()->new TransactionTemplate(manager).execute(status->{
            commands.creer(new CreateRendezvousRequest(1L,2L,LocalDateTime.of(2099,1,1,10,0)),UUID.randomUUID().toString());
            throw new IllegalStateException("rollback naissance");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(write.count()).isZero();assertThat(views.count()).isZero();
        assertThat(practitioners.count()).isZero();assertThat(outbox.count()).isZero();
    }
    @Test void lecturesCompletesSansModeleDEcritureNiServiceDistant() {
        projection.appliquer(Topics.CRENEAU_RESERVE,reserved());
        var detail=queries.obtenirDetail(900L);
        assertThat(write.count()).isZero();assertThat(queries.lister()).hasSize(1);
        assertThat(detail.rendezvous().statut()).isEqualTo("CONFIRMEE");
        assertThat(detail.patient().prenom()).isEqualTo("Ada");
        assertThat(detail.praticien().specialite()).isEqualTo("Cardiologie");
    }
    @Test void etatVientDuTopicEtUnFaitAnterieurNeFaitPasReculerLaVue() {
        var e=reserved();projection.appliquer(Topics.CRENEAU_RESERVE,e);
        assertThat(queries.obtenir(900L).statut()).isEqualTo("CONFIRMEE");
        projection.appliquer(Topics.PATIENT_VALIDE,PatientValideEvent.depuis(e,e.rendezvous()));
        assertThat(queries.obtenir(900L).statut()).isEqualTo("CONFIRMEE");
        projection.appliquer(Topics.ANNULE,RendezvousAnnuleEvent.depuis(e,e.rendezvous(),"Annulation"));
        projection.appliquer(Topics.CRENEAU_RESERVE,CreneauReserveEvent.depuis(e,e.rendezvous()));
        assertThat(queries.obtenir(900L).statut()).isEqualTo("ANNULEE");
        assertThat(queries.obtenirDetail(900L).motif()).isEqualTo("Annulation");
    }
    @Test void unGetNeRetombeJamaisSurLeModeleDEcriture() {
        var r=write.saveAndFlush(new Rendezvous(1L,2L,LocalDateTime.of(2099,1,1,10,0),"sans-vue"));
        assertThatThrownBy(()->queries.obtenirDetail(r.getId())).isInstanceOf(ResponseStatusException.class);
    }
    @Test void rejeuDeProjectionIdempotentSansMarqueInbox() {
        var e=reserved();projection.appliquer(Topics.CRENEAU_RESERVE,e);projection.appliquer(Topics.CRENEAU_RESERVE,e);
        assertThat(views.count()).isEqualTo(1);assertThat(practitioners.count()).isEqualTo(1);
        assertThat(inbox.count()).isZero();assertThat(write.count()).isZero();
    }
    @Test void vuesReconstruitesEnRejouantLesFaitsApresSuppression() {
        var e=reserved();projection.appliquer(Topics.CRENEAU_RESERVE,e);
        practitioners.deleteAll();views.deleteAll();
        projection.appliquer(Topics.CRENEAU_RESERVE,e);
        assertThat(queries.obtenirDetail(900L).patient().nom()).isEqualTo("Patient");
        assertThat(practitioners.count()).isEqualTo(1);assertThat(write.count()).isZero();
    }
}
