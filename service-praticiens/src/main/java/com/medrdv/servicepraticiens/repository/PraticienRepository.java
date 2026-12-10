package com.medrdv.servicepraticiens.repository;

import com.medrdv.servicepraticiens.entity.Praticien;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PraticienRepository
        extends JpaRepository<Praticien, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Praticien p where p.id=:id")
    java.util.Optional<Praticien> verrouiller(@org.springframework.data.repository.query.Param("id") Long id);

}