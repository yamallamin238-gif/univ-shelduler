package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.Theme;
import com.univ.univscheduler.UserSession;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.*;
import java.time.LocalTime;
import java.util.*;

public class ProfDispoPage extends Stage {

    public ProfDispoPage() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null || !"ENSEIGNANT".equals(user.getRole())) {
            new Alert(Alert.AlertType.ERROR, "Accès réservé aux enseignants").showAndWait();
            close();
            return;
        }

        setTitle("Mes Disponibilités");
        setWidth(900);
        setHeight(700);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label titre = new Label("Gérer mes disponibilités");
        titre.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill:" + Theme.TEXT + ";");

        // Combo jour
        ComboBox<String> cbJour = new ComboBox<>(FXCollections.observableArrayList(
                "LUNDI", "MARDI", "MERCREDI", "JEUDI", "VENDREDI", "SAMEDI"));
        cbJour.setValue("LUNDI");

        // Heures début/fin
        ComboBox<LocalTime> cbDebut = new ComboBox<>();
        ComboBox<LocalTime> cbFin = new ComboBox<>();
        for (int h = 7; h <= 20; h++) {
            for (int m = 0; m < 60; m += 15) {
                LocalTime t = LocalTime.of(h, m);
                cbDebut.getItems().add(t);
                cbFin.getItems().add(t);
            }
        }
        cbDebut.setValue(LocalTime.of(8, 0));
        cbFin.setValue(LocalTime.of(10, 0));

        CheckBox chkDispo = new CheckBox("Disponible sur ce créneau");
        chkDispo.setSelected(true);

        TextField tfCommentaire = new TextField();
        tfCommentaire.setPromptText("Commentaire (facultatif)");

        Button btnAjouter = new Button("Ajouter disponibilité");
        btnAjouter.setStyle(Theme.btnPrimary());

        TableView<DispoItem> table = new TableView<>();
        ObservableList<DispoItem> data = FXCollections.observableArrayList();
        table.setItems(data);

        TableColumn<DispoItem, String> colJour = new TableColumn<>("Jour");
        colJour.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().jour));

        TableColumn<DispoItem, String> colDebut = new TableColumn<>("Début");
        colDebut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().debut.toString()));

        TableColumn<DispoItem, String> colFin = new TableColumn<>("Fin");
        colFin.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().fin.toString()));

        TableColumn<DispoItem, String> colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().disponible ? "Disponible" : "Indisponible"));

        TableColumn<DispoItem, String> colComment = new TableColumn<>("Commentaire");
        colComment.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().commentaire));

        table.getColumns().addAll(colJour, colDebut, colFin, colStatut, colComment);

        chargerDisponibilites(data, user.getId());

        btnAjouter.setOnAction(e -> {
            if (cbJour.getValue() == null || cbDebut.getValue() == null || cbFin.getValue() == null) {
                new Alert(Alert.AlertType.WARNING, "Champs obligatoires").show();
                return;
            }

            if (cbDebut.getValue().isAfter(cbFin.getValue())) {
                new Alert(Alert.AlertType.WARNING, "Heure de début doit être avant la fin").show();
                return;
            }

            ajouterDisponibilite(user.getId(), cbJour.getValue(), cbDebut.getValue(), cbFin.getValue(),
                    chkDispo.isSelected(), tfCommentaire.getText());
            chargerDisponibilites(data, user.getId());
        });

        root.getChildren().addAll(titre, cbJour, cbDebut, cbFin, chkDispo, tfCommentaire, btnAjouter, table);

        setScene(new Scene(root));
        show();
    }

    private void chargerDisponibilites(ObservableList<DispoItem> data, int profId) {
        data.clear();
        String sql = "SELECT jour_semaine, heure_debut, heure_fin, est_disponible, commentaire " +
                "FROM prof_disponibilites WHERE professeur_id = ? ORDER BY jour_semaine, heure_debut";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, profId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                data.add(new DispoItem(
                        rs.getString("jour_semaine"),
                        rs.getTime("heure_debut").toLocalTime(),
                        rs.getTime("heure_fin").toLocalTime(),
                        rs.getBoolean("est_disponible"),
                        rs.getString("commentaire")
                ));
            }
        } catch (SQLException e) {
            System.err.println("[ProfDispo] Erreur chargement disponibilités : " + e.getMessage());
        }
    }

    private void ajouterDisponibilite(int profId, String jour, LocalTime debut, LocalTime fin, boolean dispo, String comm) {
        String sql = "INSERT INTO prof_disponibilites (professeur_id, jour_semaine, heure_debut, heure_fin, est_disponible, commentaire) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, profId);
            ps.setString(2, jour);
            ps.setTime(3, Time.valueOf(debut));
            ps.setTime(4, Time.valueOf(fin));
            ps.setBoolean(5, dispo);
            ps.setString(6, comm);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[ProfDispo] Erreur insertion disponibilité : " + e.getMessage());
            new Alert(Alert.AlertType.ERROR, "Impossible d'enregistrer la disponibilité : " + e.getMessage()).show();
        }
    }

    private static class DispoItem {
        String jour;
        LocalTime debut;
        LocalTime fin;
        boolean disponible;
        String commentaire;

        DispoItem(String j, LocalTime d, LocalTime f, boolean disp, String com) {
            jour = j; debut = d; fin = f; disponible = disp; commentaire = com;
        }
    }
}