package com.medrdv.rendezvous.query.entity;


import jakarta.persistence.*;
import com.medrdv.contratevent.commun.PraticienSnapshot;
@Entity @Table(name="praticien_rendezvous_vue")
public class PraticienRendezvousVue {
    @Id private Long rendezvousId;
    private Long praticienId;
    private String nom;
    private String prenom;
    private String specialite;
    private Boolean actif;
    protected PraticienRendezvousVue() {}
    public PraticienRendezvousVue(Long rdv,Long praticien) { rendezvousId=rdv;praticienId=praticien; }
    public void enrichir(PraticienSnapshot p) { if(p!=null) { praticienId=p.id();nom=p.nom();prenom=p.prenom();specialite=p.specialite();actif=p.actif(); } }
    public Long getPraticienId() { return praticienId; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getSpecialite() { return specialite; }
    public Boolean getActif() { return actif; }
}
