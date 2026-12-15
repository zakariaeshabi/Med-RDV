package com.medrdv.rendezvous.service;

import com.medrdv.rendezvous.dto.CreateRendezvousRequest;
import com.medrdv.rendezvous.dto.RendezvousDetailDto;
import com.medrdv.rendezvous.dto.RendezvousDto;
import com.medrdv.rendezvous.entity.Rendezvous;
import com.medrdv.rendezvous.feign.PatientDto;
import com.medrdv.rendezvous.feign.PraticienDto;
import com.medrdv.rendezvous.feign.ResilientRequests;
import com.medrdv.rendezvous.messaging.SagaPublisher;
import com.medrdv.rendezvous.messaging.RendezvousMapper;
import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.rendezvous.RendezvousCreeEvent;
import com.medrdv.rendezvous.repository.RendezvousRepository;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
public class RendezvousService {

    private static final Logger log =
            LoggerFactory.getLogger(RendezvousService.class);

    private final RendezvousRepository repository;
    private final ResilientRequests resilientRequests;
    private final SagaPublisher publisher;
    private final RendezvousMapper mapper;
    private final com.medrdv.rendezvous.query.RendezvousProjection projection;

    public RendezvousService(
            RendezvousRepository repository,
            ResilientRequests resilientRequests,
            SagaPublisher publisher, RendezvousMapper mapper, com.medrdv.rendezvous.query.RendezvousProjection projection) {

        this.repository = repository;
        this.resilientRequests = resilientRequests;
        this.publisher = publisher;
        this.mapper = mapper;this.projection=projection;
    }

    @Transactional
    public RendezvousDto creer(CreateRendezvousRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 255) {
            throw new IllegalArgumentException("Cle d'idempotence invalide");
        }
        var precedent = repository.findByIdempotencyKey(idempotencyKey);
        if (precedent.isPresent()) {
            Rendezvous r = precedent.get();
            if (!r.getPatientId().equals(request.patientId()) || !r.getPraticienId().equals(request.praticienId())
                    || !r.getDateHeure().equals(request.dateHeure())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cle deja utilisee pour une autre demande");
            }
            return toDto(r);
        }
        LocalDateTime date = request.dateHeure();
        if (!date.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("La date du rendez-vous doit etre future");
        }
        if (date.getMinute() % 30 != 0 || date.getSecond() != 0 || date.getNano() != 0) {
            throw new IllegalArgumentException("Le creneau doit commencer a :00 ou :30");
        }
        Rendezvous saved = repository.saveAndFlush(new Rendezvous(
                request.patientId(), request.praticienId(), date, idempotencyKey));
        var snapshot=mapper.toPayload(saved);
        projection.naissance(snapshot);
        publisher.apresCommit(Topics.CREE,RendezvousCreeEvent.creer(idempotencyKey,snapshot));
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public RendezvousDto obtenir(Long id) {
        return toDto(charger(id));
    }

    @RateLimiter(
            name = "consultation",
            fallbackMethod = "consultationLimitee"
    )
    @Transactional(readOnly = true)
    public RendezvousDetailDto obtenirDetail(Long id) {
        Rendezvous rendezvous = charger(id);

        PatientDto patient =
                resilientRequests.patientLecture(
                        rendezvous.getPatientId()
                );

        PraticienDto praticien =
                resilientRequests.praticienLecture(
                        rendezvous.getPraticienId()
                );

        return new RendezvousDetailDto(
                toDto(rendezvous),
                patient,
                praticien
        );
    }

    private Rendezvous charger(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rendez-vous introuvable"
                ));
    }

    private RendezvousDto toDto(Rendezvous rendezvous) {
        return new RendezvousDto(
                rendezvous.getId(),
                rendezvous.getPatientId(),
                rendezvous.getPraticienId(),
                rendezvous.getDateHeure(),
                rendezvous.getStatut().name()
        );
    }

    public RendezvousDetailDto consultationLimitee(
            Long id,
            RequestNotPermitted cause) {

        log.warn(
                "Quota consultation atteint : donnees locales seules"
        );

        return new RendezvousDetailDto(
                toDto(charger(id)),
                null,
                null
        );
    }
}
