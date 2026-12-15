package com.medrdv.rendezvous.dto;


public record RendezvousDetailDto(RendezvousDto rendezvous,PatientVueDto patient,
        PraticienVueDto praticien,Long reservationId,String motif) {}
