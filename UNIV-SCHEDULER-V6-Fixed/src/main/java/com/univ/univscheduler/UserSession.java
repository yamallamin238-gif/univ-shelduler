package com.univ.univscheduler;

/**
 * Singleton qui garde l'utilisateur actuellement connecté en mémoire.
 * Permet d'accéder à l'utilisateur et son rôle depuis n'importe où dans l'application.
 */
public class UserSession {

    private static UserSession instance;
    private Utilisateur utilisateurConnecte;

    private UserSession() {}  // Constructeur privé

    public static UserSession getInstance() {
        if (instance == null) {
            instance = new UserSession();
        }
        return instance;
    }

    public void setUtilisateurConnecte(Utilisateur utilisateur) {
        this.utilisateurConnecte = utilisateur;
    }

    public Utilisateur getUtilisateurConnecte() {
        return utilisateurConnecte;
    }

    public boolean estConnecte() {
        return utilisateurConnecte != null;
    }

    public String getRoleConnecte() {
        return estConnecte() ? utilisateurConnecte.getRole() : null;
    }

    public void deconnecter() {
        utilisateurConnecte = null;
    }

    public boolean hasRole(String role) {
        return estConnecte() && role.equalsIgnoreCase(utilisateurConnecte.getRole());
    }

    // Méthode pratique pour vérifier les droits
    public boolean isAdmin() {
        return hasRole("ADMIN");
    }

    public boolean isGestionnaire() {
        return hasRole("GESTIONNAIRE");
    }

    public boolean isEnseignant() {
        return hasRole("ENSEIGNANT");
    }

    public boolean isEtudiant() {
        return hasRole("ETUDIANT");
    }

    public void setRememberMe(boolean b) {
    }
}