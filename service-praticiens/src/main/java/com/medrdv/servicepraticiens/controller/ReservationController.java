package com.medrdv.servicepraticiens.controller;


import com.medrdv.servicepraticiens.repository.ReservationRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.LocalDateTime;

/** Lecture de controle : aucune ecriture de reservation par HTTP. */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationRepository reservations;
    public ReservationController(ReservationRepository reservations) { this.reservations=reservations; }
    public record ReservationDto(Long id,Long rendezvousId,Long praticienId,Long patientId,
                                 LocalDateTime dateHeure,String statut) {}
    @GetMapping("/rendezvous/{id}")
    public ReservationDto obtenir(@PathVariable Long id) {
        var r=reservations.findByRendezvousId(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new ReservationDto(r.getId(),r.getRendezvousId(),r.getPraticienId(),r.getPatientId(),r.getDateHeure(),r.getStatut());
    }
}
