package com.medrdv.servicerendezvous;

import com.medrdv.rendezvous.RendezvousApplication;
import com.medrdv.rendezvous.entity.Rendezvous;
import com.medrdv.rendezvous.repository.RendezvousRepository;
import com.medrdv.rendezvous.repository.messaging.*;
import com.medrdv.rendezvous.messaging.*;
import com.medrdv.contratevent.commun.*;
import com.medrdv.contratevent.rendezvous.RendezvousCreeEvent;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes=RendezvousApplication.class,properties={
    "spring.config.location=classpath:/application-test.properties","app.outbox.enabled=false"})
class OutboxInboxTests {
    @Autowired SagaPublisher publisher;
    @Autowired RendezvousRepository rendezvous;
    @Autowired OutboxEventRepository outbox;
    @Autowired ProcessedEventRepository processed;
    @Autowired RendezvousMapper mapper;
    @Autowired OutboxRelay relay;
    @Autowired Inbox inbox;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean KafkaTemplate<String,String> kafka;
    TransactionTemplate tx;
    @BeforeEach void prepare() {
        tx=new TransactionTemplate(manager);outbox.deleteAll();processed.deleteAll();rendezvous.deleteAll();
    }
    RendezvousCreeEvent event() {
        var r=rendezvous.saveAndFlush(new Rendezvous(1L,2L,LocalDateTime.of(2099,1,1,10,0),UUID.randomUUID().toString()));
        return RendezvousCreeEvent.creer(r.getIdempotencyKey(),mapper.toPayload(r));
    }
    @Test void rollbackAnnuleLeMetierEtLoutboxEtNemetRien() {
        assertThatThrownBy(()->tx.execute(status->{
            publisher.apresCommit(Topics.CREE,event());throw new IllegalStateException("rollback voulu");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(rendezvous.count()).isZero();assertThat(outbox.count()).isZero();verifyNoInteractions(kafka);
    }
    @Test void ackSeulMarqueEnvoyeEtLaChaineStockeeEstEnvoyeeSansReencodage() {
        var future=new CompletableFuture<SendResult<String,String>>();
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(future);
        tx.execute(status->{publisher.apresCommit(Topics.CREE,event());return null;});
        var row=outbox.findAll().get(0);
        assertThat(row.getStatut()).isZero();assertThat(row.getEnvoyeLe()).isNull();
        assertThat(row.getPayload()).startsWith("{").contains("\"eventId\"");
        verify(kafka).send(row.getTopic(),row.getClePartition(),row.getPayload());
        future.complete(null);
        var sent=outbox.findById(row.getId()).orElseThrow();
        assertThat(sent.getStatut()).isEqualTo(1);assertThat(sent.getEnvoyeLe()).isNotNull();
    }
    @Test void echecDePublicationConserveLaLigneEtLeRelaisPeutLaReprendre() {
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka arrete")));
        tx.execute(status->{publisher.apresCommit(Topics.CREE,event());return null;});
        var row=outbox.findAll().get(0);assertThat(row.getStatut()).isZero();
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(CompletableFuture.completedFuture(null));
        relay.envoyer(row);
        assertThat(outbox.findById(row.getId()).orElseThrow().getStatut()).isEqualTo(1);
    }
    @Test void filtreDageIgnoreUnEnvoiEncoreRecent() {
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(new CompletableFuture<>());
        tx.execute(status->{publisher.apresCommit(Topics.CREE,event());return null;});
        assertThat(outbox.findTop100ByStatutAndCreeLeBeforeOrderById(0,Instant.now().minusSeconds(15))).isEmpty();
        assertThat(outbox.findTop100ByStatutAndCreeLeBeforeOrderById(0,Instant.now().plusSeconds(1))).hasSize(1);
    }
    @Test void inboxDansLaTransactionDuMetierEstSilencieuseSurRejeuEtRollbackable() {
        UUID id=UUID.randomUUID();
        assertThatThrownBy(()->tx.execute(status->{assertThat(inbox.marquerTraite(id)).isTrue();throw new IllegalStateException("effet echoue");})).isInstanceOf(IllegalStateException.class);
        assertThat(processed.existsById(id)).isFalse();
        tx.execute(status->{assertThat(inbox.marquerTraite(id)).isTrue();return null;});
        tx.execute(status->{assertThat(inbox.marquerTraite(id)).isFalse();return null;});
        assertThat(processed.count()).isEqualTo(1);
    }
}
