package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.Theme;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.sql.*;
import java.time.format.DateTimeFormatter;

public class HistoriquePage extends Stage {

    public HistoriquePage() {
        setTitle("Historique des Réservations");
        setWidth(1100);
        setHeight(750);
        centerOnScreen();

        VBox root = new VBox(30);
        root.setPadding(new Insets(40));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label titre = new Label("Historique des Réservations");
        titre.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill:" + Theme.TEXT + ";");

        TableView<Reservation> table = new TableView<>();
        table.setPlaceholder(new Label("Aucune réservation trouvée dans l'historique"));

        // Colonnes
        TableColumn<Reservation, String> colSalle = new TableColumn<>("Salle");
        colSalle.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().salleNumero));

        TableColumn<Reservation, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().jour));

        TableColumn<Reservation, String> colHeure = new TableColumn<>("Heure début");
        colHeure.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().heureDebut));

        TableColumn<Reservation, Integer> colDuree = new TableColumn<>("Durée (min)");
        colDuree.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().duree).asObject());

        TableColumn<Reservation, String> colMotif = new TableColumn<>("Motif");
        colMotif.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().motif));

        TableColumn<Reservation, String> colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().statut));

        // Coloration dynamique du statut
        colStatut.setCellFactory(column -> new TableCell<Reservation, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    switch (item.toUpperCase()) {
                        case "VALIDEE" -> setStyle("-fx-text-fill: #10b981; -fx-font-weight: bold;");
                        case "EN_ATTENTE" -> setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
                        case "REFUSEE" -> setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                        default -> setStyle("");
                    }
                }
            }
        });

        TableColumn<Reservation, String> colCreePar = new TableColumn<>("Créé par");
        colCreePar.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().creePar));

        table.getColumns().addAll(colSalle, colDate, colHeure, colDuree, colMotif, colStatut, colCreePar);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        chargerHistorique(table);

        root.getChildren().addAll(titre, table);

        setScene(new Scene(root));
        show();
    }

    private void chargerHistorique(TableView<Reservation> table) {
        ObservableList<Reservation> list = FXCollections.observableArrayList();

        String sql = """
            SELECT 
                s.numero AS salle_numero,
                r.date_reservation AS jour,
                r.heure_debut,
                r.duree,
                r.motif,
                r.statut,
                u.email AS cree_par
            FROM reservations_ponctuelles r
            JOIN salles s ON r.salle_id = s.id
            JOIN utilisateurs u ON r.utilisateur_id = u.id
            ORDER BY r.date_reservation DESC, r.heure_debut DESC
            LIMIT 100
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            DateTimeFormatter heureFmt = DateTimeFormatter.ofPattern("HH:mm");

            while (rs.next()) {
                Reservation r = new Reservation();
                r.salleNumero = rs.getString("salle_numero") != null ? rs.getString("salle_numero") : "—";
                r.jour = rs.getDate("jour") != null ? rs.getDate("jour").toLocalDate().format(dateFmt) : "—";
                r.heureDebut = rs.getTime("heure_debut") != null ? rs.getTime("heure_debut").toLocalTime().format(heureFmt) : "—";
                r.duree = rs.getInt("duree");
                r.motif = rs.getString("motif") != null ? rs.getString("motif") : "—";
                r.statut = rs.getString("statut") != null ? rs.getString("statut") : "—";
                r.creePar = rs.getString("cree_par") != null ? rs.getString("cree_par") : "—";
                list.add(r);
            }

            table.setItems(list);

        } catch (SQLException ex) {
            System.err.println("[Historique] Erreur chargement : " + ex.getMessage());
            new Alert(Alert.AlertType.ERROR, "Erreur lors du chargement de l'historique : " + ex.getMessage()).showAndWait();
        }
    }

    private static class Reservation {
        String salleNumero;
        String jour;
        String heureDebut;
        int duree;
        String motif;
        String statut;
        String creePar;
    }
}