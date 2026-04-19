package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.beans.property.SimpleIntegerProperty;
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

public class AdminBatimentsPage extends Stage {

    private TableView<Batiment> table = new TableView<>();
    private ObservableList<Batiment> batiments = FXCollections.observableArrayList();

    public AdminBatimentsPage() {
        setTitle("Gestion des bâtiments - Admin");
        setWidth(900);
        setHeight(600);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30));

        Label titre = new Label("Gestion des bâtiments");
        titre.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");

        Button btnAjouter = new Button("Ajouter bâtiment");
        btnAjouter.setOnAction(e -> showAjouterDialog());

        // Table
        TableColumn<Batiment, String> colNom = new TableColumn<>("Nom");
        colNom.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().nom));

        TableColumn<Batiment, String> colLocalisation = new TableColumn<>("Localisation");
        colLocalisation.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().localisation));

        TableColumn<Batiment, Integer> colEtages = new TableColumn<>("Étages");
        colEtages.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().nbEtages).asObject());

        table.getColumns().addAll(colNom, colLocalisation, colEtages);
        table.setItems(batiments);

        root.getChildren().addAll(titre, btnAjouter, table);

        setScene(new Scene(root));
        chargerBatiments();
        show();
    }

    private void chargerBatiments() {
        batiments.clear();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM batiments ORDER BY nom")) {

            while (rs.next()) {
                Batiment b = new Batiment();
                b.id = rs.getInt("id");
                b.nom = rs.getString("nom");
                b.localisation = rs.getString("localisation");
                b.nbEtages = rs.getInt("nb_etages");
                batiments.add(b);
            }
        } catch (SQLException e) {
            new Alert(Alert.AlertType.ERROR, "Erreur").show();
        }
    }

    private void showAjouterDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Ajouter un bâtiment");

        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));

        TextField nomField = new TextField();
        nomField.setPromptText("Nom du bâtiment (ex: Bâtiment A)");

        TextField locField = new TextField();
        locField.setPromptText("Localisation");

        Spinner<Integer> etagesSpinner = new Spinner<>(0, 20, 0);
        etagesSpinner.setEditable(true);

        Button btnSave = new Button("Enregistrer");
        btnSave.setOnAction(e -> {
            String nom = nomField.getText().trim();
            String loc = locField.getText().trim();
            int etages = etagesSpinner.getValue();

            if (nom.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Nom requis").show();
                return;
            }

            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "INSERT INTO batiments (nom, localisation, nb_etages) VALUES (?, ?, ?)")) {
                ps.setString(1, nom);
                ps.setString(2, loc);
                ps.setInt(3, etages);
                ps.executeUpdate();
                new Alert(Alert.AlertType.INFORMATION, "Succès").show();
                chargerBatiments();
                dialog.close();
            } catch (SQLException ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur").show();
            }
        });

        vbox.getChildren().addAll(
                new Label("Nom :"), nomField,
                new Label("Localisation :"), locField,
                new Label("Nombre d'étages :"), etagesSpinner,
                btnSave
        );

        dialog.setScene(new Scene(vbox, 400, 300));
        dialog.showAndWait();
    }

    private static class Batiment {
        int id;
        String nom;
        String localisation;
        int nbEtages;
    }
}
