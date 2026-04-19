package com.univ.univscheduler;

/**
 * Représente un utilisateur du système UNIV-SCHEDULER.
 * Supporte les 4 rôles : ADMIN, GESTIONNAIRE, ENSEIGNANT, ETUDIANT.
 * Les étudiants ont un groupe et un niveau (L1→M2).
 */
public class Utilisateur {

    private int    id;
    private String email;
    private String motDePasse;
    private String nom;
    private String prenom;
    private String role;

    // ─── Champs spécifiques aux étudiants ───
    /** ID du groupe/classe de l'étudiant (ex: 3 = L2-GLSI) */
    private int    groupeId;
    /** Nom du groupe/classe (ex: "L2-GLSI", "M1-SRI") */
    private String groupeNom;
    /** Niveau d'études : L1, L2, L3, M1, M2 */
    private String niveau;
    /** Département : Informatique, Mathématiques, etc. */
    private String departement;

    public Utilisateur() {}

    public Utilisateur(int id, String email, String motDePasse,
                       String nom, String prenom, String role) {
        this.id = id; this.email = email; this.motDePasse = motDePasse;
        this.nom = nom; this.prenom = prenom; this.role = role;
    }

    // ─── Getters / Setters de base ───
    public int    getId()           { return id; }
    public void   setId(int id)     { this.id = id; }

    public String getEmail()           { return email; }
    public void   setEmail(String v)   { this.email = v; }

    public String getMotDePasse()           { return motDePasse; }
    public void   setMotDePasse(String v)   { this.motDePasse = v; }

    public String getNom()          { return nom; }
    public void   setNom(String v)  { this.nom = v; }

    public String getPrenom()           { return prenom; }
    public void   setPrenom(String v)   { this.prenom = v; }

    public String getRole()          { return role; }
    public void   setRole(String v)  { this.role = v; }

    // ─── Getters / Setters étudiant ───
    public int    getGroupeId()           { return groupeId; }
    public void   setGroupeId(int v)      { this.groupeId = v; }

    public String getGroupeNom()          { return groupeNom; }
    public void   setGroupeNom(String v)  { this.groupeNom = v; }

    public String getNiveau()          { return niveau; }
    public void   setNiveau(String v)  { this.niveau = v; }

    public String getDepartement()          { return departement; }
    public void   setDepartement(String v)  { this.departement = v; }

    // ─── Helpers ───
    public String getNomComplet() { return (prenom != null ? prenom : "") + " " + (nom != null ? nom : ""); }

    public String getNiveauLabel() { return Theme.niveauLabel(niveau); }

    public boolean isEtudiant()    { return "ETUDIANT".equals(role); }
    public boolean isEnseignant()  { return "ENSEIGNANT".equals(role); }
    public boolean isGestionnaire(){ return "GESTIONNAIRE".equals(role); }
    public boolean isAdmin()       { return "ADMIN".equals(role); }

    @Override
    public String toString() {
        return "Utilisateur{id=" + id + ", email='" + email + "', role='" + role +
                "', niveau='" + niveau + "', groupe='" + groupeNom + "'}";
    }

    /** Méthode compat (ancienne signature) */
    public void setLogin(String email) { this.email = email; }
}