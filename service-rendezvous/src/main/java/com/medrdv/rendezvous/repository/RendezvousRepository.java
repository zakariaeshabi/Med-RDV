package com.medrdv.rendezvous.repository;


import com.medrdv.rendezvous.entity.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.Optional;

public interface RendezvousRepository extends JpaRepository<Rendezvous,Long> {
    Optional<Rendezvous> findByIdempotencyKey(String idempotencyKey);
    @Modifying(clearAutomatically=true, flushAutomatically=true)
    @Query("update Rendezvous r set r.statut=:cible, r.emailPatient=:email, "
        + "r.reservationId=:reservation, r.nomPraticien=:nom, r.motif=:motif "
        + "where r.id=:id and r.idempotencyKey=:correlation and r.patientId=:patient "
        + "and r.praticienId=:praticien and r.dateHeure=:date and r.statut in :sources")
    int transition(@Param("id") Long id, @Param("correlation") String correlation,
        @Param("patient") Long patient, @Param("praticien") Long praticien,
        @Param("date") java.time.LocalDateTime date,
        @Param("sources") Collection<StatutRendezvous> sources, @Param("cible") StatutRendezvous cible,
        @Param("email") String email, @Param("reservation") Long reservation,
        @Param("nom") String nom, @Param("motif") String motif);
}
