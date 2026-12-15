package com.medrdv.rendezvous.query.repository;


import com.medrdv.rendezvous.query.entity.RendezvousVue;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface RendezvousVueRepository extends JpaRepository<RendezvousVue,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from RendezvousVue v where v.id=:id")
    Optional<RendezvousVue> verrouiller(@Param("id") Long id);
}
