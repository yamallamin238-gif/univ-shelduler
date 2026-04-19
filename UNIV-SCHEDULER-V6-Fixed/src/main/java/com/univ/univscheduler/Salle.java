package com.univ.univscheduler;

public class Salle {
    private int id;
    private String numero;
    private int capacite;
    private String typeSalle;
    private String batiment;      // Nom du bâtiment (ou "—" si inconnu)
    private String equipements;   // Liste séparée par virgules (ex: "Vidéoprojecteur, Climatisation")
    private String statut;        // "Disponible" ou "Occupée"

    // Constructeur vide (obligatoire pour JavaFX)
    public Salle() {}

    // Constructeur minimal (utilisé dans chargerSalles du dashboard)
    public Salle(int id, String numero, int capacite, String typeSalle) {
        this.id = id;
        this.numero = numero;
        this.capacite = capacite;
        this.typeSalle = typeSalle;
        this.batiment = "—";
        this.equipements = "Aucun";
        this.statut = "Inconnu";
    }

    // Getters et setters complets
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public int getCapacite() { return capacite; }
    public void setCapacite(int capacite) { this.capacite = capacite; }

    public String getTypeSalle() { return typeSalle; }
    public void setTypeSalle(String typeSalle) { this.typeSalle = typeSalle; }

    public String getBatiment() { return batiment; }
    public void setBatiment(String batiment) { this.batiment = batiment; }

    public String getEquipements() { return equipements; }
    public void setEquipements(String equipements) { this.equipements = equipements; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    @Override
    public String toString() {
        return "Salle{" +
                "id=" + id +
                ", numero='" + numero + '\'' +
                ", capacite=" + capacite +
                ", typeSalle='" + typeSalle + '\'' +
                ", batiment='" + batiment + '\'' +
                ", equipements='" + equipements + '\'' +
                ", statut='" + statut + '\'' +
                '}';
    }
}