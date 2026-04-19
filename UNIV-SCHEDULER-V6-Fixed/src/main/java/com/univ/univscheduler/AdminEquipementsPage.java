package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.*;

public class AdminEquipementsPage extends Stage {

    private TableView<Equipement> table = new TableView<>();
    private ObservableList<Equipement> equipements = FXCollections.observableArrayList();

    public AdminEquipementsPage() {
        setTitle("Gestion des équipements - Admin");
        setWidth(800);
        setHeight(600);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30));

        Label titre = new Label("Gestion des équipements");
        titre.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");

        Button btnAjouter = new Button("Ajouter un équipement");
        btnAjouter.setStyle("-fx-background-color: #10b981; -fx-text-fill: white;");
        btnAjouter.setOnAction(e -> showAjouterDialog());

        TableColumn<Equipement, String> colNom = new TableColumn<>("Nom");
        colNom.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().nom));
        colNom.setPrefWidth(400);

        table.getColumns().add(colNom);
        table.setItems(equipements);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        root.getChildren().addAll(titre, btnAjouter, table);

        setScene(new Scene(root));
        chargerEquipements();
        show();
    }

    private void chargerEquipements() {
        equipements.clear();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, nom FROM equipement ORDER BY nom")) {

            while (rs.next()) {
                Equipement eq = new Equipement();
                eq.id = rs.getInt("id");
                eq.nom = rs.getString("nom");
                equipements.add(eq);
            }
        } catch (SQLException e) {
            new Alert(Alert.AlertType.ERROR, "Erreur").show();
        }
    }

    private void showAjouterDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Ajouter un équipement");

        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));

        TextField nomField = new TextField();
        nomField.setPromptText("Nom (ex: Vidéoprojecteur)");

        Button btnSave = new Button("Enregistrer");
        btnSave.setOnAction(e -> {
            String nom = nomField.getText().trim();
            if (nom.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Nom requis").show();
                return;
            }

            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("INSERT INTO equipement (nom) VALUES (?)")) {
                ps.setString(1, nom);
                ps.executeUpdate();
                new Alert(Alert.AlertType.INFORMATION, "Succès").show();
                chargerEquipements();
                dialog.close();
            } catch (SQLException ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur").show();
            }
        });

        vbox.getChildren().addAll(new Label("Nom :"), nomField, btnSave);

        dialog.setScene(new Scene(vbox, 400, 200));
        dialog.showAndWait();
    }

    private static class Equipement {
        int id;
        String nom;
    }
}