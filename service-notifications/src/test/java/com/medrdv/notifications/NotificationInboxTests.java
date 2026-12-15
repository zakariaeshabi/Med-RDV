package com.medrdv.notifications;
import com.medrdv.notifications.messaging.NotificationConsumer;
import com.medrdv.notifications.repository.messaging.ProcessedEventRepository;
import com.medrdv.notifications.service.NotificationService;
import com.medrdv.contratevent.commun.RendezvousPayload;
import com.medrdv.contratevent.rendezvous.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
@SpringBootTest(properties="spring.config.location=classpath:/application-test.properties")
class NotificationInboxTests {
    @Autowired NotificationConsumer consumer;
    @Autowired ProcessedEventRepository processed;
    @MockitoBean NotificationService service;
    @BeforeEach void prepare() { processed.deleteAll(); }
    RendezvousConfirmeEvent event() {
        var r=new RendezvousPayload(1L,2L,3L,"test@example.test",Instant.now(),LocalDateTime.of(2099,1,1,10,0),"CONFIRMEE",1L,"Docteur Test");
        return RendezvousConfirmeEvent.depuis(RendezvousCreeEvent.creer(UUID.randomUUID().toString(),r),r);
    }
    @Test void memeOccurrenceNeDeclencheQuunEmail() {
        var e=event();consumer.confirme(e);consumer.confirme(e);
        verify(service,times(1)).envoyerEmail(any());assertThat(processed.count()).isEqualTo(1);
    }
    @Test void echecSmtpAnnuleLaMarquePuisLeRejeuPeutReussir() {
        var e=event();doThrow(new IllegalStateException("SMTP en panne")).doNothing().when(service).envoyerEmail(any());
        assertThatThrownBy(()->consumer.confirme(e)).isInstanceOf(IllegalStateException.class);
        assertThat(processed.existsById(e.eventId())).isFalse();
        consumer.confirme(e);assertThat(processed.existsById(e.eventId())).isTrue();
    }
}
