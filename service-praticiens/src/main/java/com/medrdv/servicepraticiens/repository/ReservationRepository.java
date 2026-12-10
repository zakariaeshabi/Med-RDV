package com.medrdv.servicepraticiens.repository;


import com.medrdv.servicepraticiens.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.Optional;
public interface ReservationRepository extends JpaRepository<Reservation,Long> {
    Optional<Reservation> findByRendezvousId(Long id);
    boolean existsByPraticienActifIdAndDateHeure(Long id,LocalDateTime date);
    boolean existsByPatientActifIdAndDateHeure(Long id,LocalDateTime date);
}
