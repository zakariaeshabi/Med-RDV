package com.medrdv.servicepraticiens.entity;


import jakarta.persistence.*;

/** Tombstone : une annulation arrivee avant la reservation interdit une acquisition tardive. */
@Entity
@Table(name="annulation_rendezvous")
public class AnnulationRendezvous {
    @Id private Long rendezvousId;
    protected AnnulationRendezvous() {}
    public AnnulationRendezvous(Long id) { rendezvousId=id; }
}
