package com.medrdv.rendezvous.query;


import com.medrdv.rendezvous.query.entity.RendezvousVue;
import com.medrdv.rendezvous.query.repository.*;
import com.medrdv.rendezvous.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.List;
@Service @Transactional(readOnly=true)
public class RendezvousQueryService {
    private final RendezvousVueRepository vues;
    private final PraticienRendezvousVueRepository praticiens;
    public RendezvousQueryService(RendezvousVueRepository vues,PraticienRendezvousVueRepository praticiens) { this.vues=vues;this.praticiens=praticiens; }
    private RendezvousVue charger(Long id) { return vues.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Vue de rendez-vous introuvable")); }
    private RendezvousDto dto(RendezvousVue v) { return new RendezvousDto(v.getId(),v.getPatientId(),v.getPraticienId(),v.getDateHeure(),v.getStatut()); }
    public RendezvousDto obtenir(Long id) { return dto(charger(id)); }
    public List<RendezvousDto> lister() { return vues.findAll().stream().map(this::dto).toList(); }
    public RendezvousDetailDto obtenirDetail(Long id) {
        var v=charger(id);var p=praticiens.findById(id).orElse(null);
        return new RendezvousDetailDto(dto(v),new PatientVueDto(v.getPatientId(),v.getNomPatient(),v.getPrenomPatient(),v.getEmailPatient(),v.getPatientActif()),
                new PraticienVueDto(v.getPraticienId(),p==null?null:p.getNom(),p==null?null:p.getPrenom(),p==null?null:p.getSpecialite(),p==null?null:p.getActif()),v.getReservationId(),v.getMotif());
    }
}
