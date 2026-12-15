package com.medrdv.rendezvous.service;

import com.medrdv.rendezvous.dto.CreateRendezvousRequest;
import com.medrdv.rendezvous.dto.RendezvousDto;
import com.medrdv.rendezvous.entity.Rendezvous;
import com.medrdv.rendezvous.messaging.SagaPublisher;
import com.medrdv.rendezvous.messaging.RendezvousMapper;
import com.medrdv.contratevent.commun.Topics;
import com.medrdv.contratevent.rendezvous.RendezvousCreeEvent;
import com.medrdv.rendezvous.repository.RendezvousRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
public class RendezvousService {


    private final RendezvousRepository repository;
    private final com.medrdv.rendezvous.query.RendezvousProjection projection;
    private final SagaPublisher publisher;
    private final RendezvousMapper mapper;

    public RendezvousService(
            RendezvousRepository repository,
            com.medrdv.rendezvous.query.RendezvousProjection projection,
            SagaPublisher publisher, RendezvousMapper mapper) {

        this.repository = repository;
        this.projection = projection;
        this.publisher = publisher;
        this.mapper = mapper;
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
        publisher.apresCommit(Topics.CREE, RendezvousCreeEvent.creer(idempotencyKey,snapshot));
        return toDto(saved);
    }

    private RendezvousDto toDto(Rendezvous r) {
        return new RendezvousDto(r.getId(),r.getPatientId(),r.getPraticienId(),r.getDateHeure(),r.getStatut().name());
    }
}
