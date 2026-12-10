package com.medrdv.contratevent.commun;

public final class Topics {
    private Topics() {}
    public static final String CREE = "commande.cree";
    public static final String PATIENT_VALIDE = "commande.client.validee";
    public static final String PATIENT_REFUSE = "commande.client.refusee";
    public static final String CRENEAU_RESERVE = "commande.produit.reservee";
    public static final String CRENEAU_REFUSE = "commande.produit.refusee";
    public static final String CONFIRME = "commande.confirmee";
    public static final String ANNULE = "commande.annulee";
}
