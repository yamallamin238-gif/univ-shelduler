package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.UserSession;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.*;

public class GestionInfrastructuresPage extends Stage {

    public GestionInfrastructuresPage() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null || !"ADMIN".equals(user.getRole())) {
            new Alert(Alert.AlertType.ERROR, "Accès réservé aux administrateurs").showAndWait();
            close();
            return;
        }

        setTitle("Gestion des Infrastructures");
        setWidth(1350);
        setHeight(850);
        centerOnScreen();

        TabPane tabPane = new TabPane();

        // Onglet 1 : Bâtiments
        Tab tabBatiments = new Tab("Bâtiments");
        tabBatiments.setContent(creerOngletBatiments());

        // Onglet 2 : Salles
        Tab tabSalles = new Tab("Salles");
        tabSalles.setContent(creerOngletSalles());

        // Onglet 3 : Équipements
        Tab tabEquipements = new Tab("Équipements");
        tabEquipements.setContent(creerOngletEquipements());

        // Onglet 4 : Recherche avancée
        Tab tabRecherche = new Tab("Recherche Avancée");
        tabRecherche.setContent(creerOngletRechercheAvancee());

        tabPane.getTabs().addAll(tabBatiments, tabSalles, tabEquipements, tabRecherche);

        VBox root = new VBox(tabPane);
        root.setPadding(new Insets(15));

        setScene(new Scene(root));
        show();
    }

    // ================================================
    // 1. GESTION DES BÂTIMENTS
    // ================================================
    private VBox creerOngletBatiments() {
        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));

        Label titre = new Label("Gestion des Bâtiments");
        titre.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        TableView<Batiment> table = new TableView<>();
        // Colonnes : Nom, Localisation, Étages
        // ... (ajoute les colonnes comme dans tes autres pages)

        Button btnAjouter = new Button("Ajouter un bâtiment");
        btnAjouter.setStyle("-fx-background-color: #10b981; -fx-text-fill: white;");

        vbox.getChildren().addAll(titre, table, btnAjouter);
        return vbox;
    }

    // ================================================
    // 2. GESTION DES SALLES (déjà existante + améliorée)
    // ================================================
    private VBox creerOngletSalles() {
        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));

        Label titre = new Label("Gestion des Salles");
        titre.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        // Table des salles (numéro, capacité, type, bâtiment)
        TableView<Salle> table = new TableView<>();

        Button btnAjouter = new Button("Nouvelle Salle");
        btnAjouter.setStyle("-fx-background-color: #10b981; -fx-text-fill: white;");

        vbox.getChildren().addAll(titre, table, btnAjouter);
        return vbox;
    }

    // ================================================
    // 3. GESTION DES ÉQUIPEMENTS
    // ================================================
    private VBox creerOngletEquipements() {
        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));

        Label titre = new Label("Gestion des Équipements");
        titre.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        // Table des équipements
        TableView<Equipement> table = new TableView<>();

        Button btnAjouter = new Button("Ajouter un équipement");
        btnAjouter.setStyle("-fx-background-color: #10b981; -fx-text-fill: white;");

        vbox.getChildren().addAll(titre, table, btnAjouter);
        return vbox;
    }

    // ================================================
    // 4. RECHERCHE AVANCÉE DE SALLES
    // ================================================
    private VBox creerOngletRechercheAvancee() {
        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));

        Label titre = new Label("Recherche Avancée de Salles");
        titre.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        // Filtres : Capacité, Type, Équipements, Disponibilité
        HBox filtres = new HBox(15);
        // ... ComboBox capacité, type, équipements, date/heure

        Button btnRechercher = new Button("Rechercher");
        btnRechercher.setStyle("-fx-background-color: #3b82f6; -fx-text-fill: white;");

        TableView<Salle> resultats = new TableView<>();

        vbox.getChildren().addAll(titre, filtres, btnRechercher, resultats);
        return vbox;
    }

    // Classes internes (tu peux les ajouter en bas)
    public static class Batiment { /* nom, localisation, etages */ }
    public static class Equipement { /* nom, type, quantité */ }
    // etc.

    // Tu peux me demander les classes internes complètes si tu veux.
}