package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ExportPage extends Stage {

    public ExportPage() {
        setTitle("Exporter les réservations");
        setWidth(680);
        setHeight(580);
        centerOnScreen();

        VBox root = new VBox(35);
        root.setPadding(new Insets(50));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label titre = new Label("Exporter les réservations");
        titre.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill:" + Theme.TEXT + ";");

        Label info = new Label("Sélectionnez la période et le format d'export");
        info.setStyle("-fx-font-size: 14px; -fx-text-fill:" + Theme.TEXT3 + ";");

        // Choix période
        HBox periodeBox = new HBox(25);
        periodeBox.setAlignment(Pos.CENTER);

        Label lblPeriode = new Label("Période :");
        lblPeriode.setStyle("-fx-font-size: 16px; -fx-font-weight: 600;");

        DatePicker dpDebut = new DatePicker(LocalDate.now().minusMonths(1));
        DatePicker dpFin = new DatePicker(LocalDate.now());

        periodeBox.getChildren().addAll(lblPeriode, dpDebut, new Label("au"), dpFin);

        // Boutons export
        Button btnCSV = new Button("Exporter en CSV (Excel)");
        btnCSV.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 18px; -fx-padding: 18 70; -fx-background-radius: 50;");

        Button btnPDF = new Button("Exporter en PDF");
        btnPDF.setStyle("-fx-background-color: #d97706; -fx-text-fill: white; -fx-font-size: 18px; -fx-padding: 18 70; -fx-background-radius: 50;");

        // Actions
        btnCSV.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Enregistrer en CSV");
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
            File file = fileChooser.showSaveDialog(this);

            if (file != null) {
                exportToCSV(file, dpDebut.getValue(), dpFin.getValue());
            }
        });

        btnPDF.setOnAction(e -> {
            showAlert(Alert.AlertType.INFORMATION, "PDF", "Export PDF non implémenté dans cette version (utilise iText ou PDFBox pour la suite).");
        });

        HBox boutons = new HBox(50, btnCSV, btnPDF);
        boutons.setAlignment(Pos.CENTER);

        root.getChildren().addAll(titre, info, periodeBox, boutons);

        setScene(new Scene(root));
        show();
    }

    private void exportToCSV(File file, LocalDate debut, LocalDate fin) {
        String sql = """
            SELECT
                s.numero                                          AS Salle,
                r.date_reservation                               AS Date,
                r.heure_debut                                    AS Début,
                r.heure_fin                                      AS Fin,
                COALESCE(r.motif, r.type_evenement, '—')         AS Description,
                r.statut                                          AS Statut,
                CONCAT(u.prenom,' ',u.nom)                       AS Créé_par
            FROM reservations_ponctuelles r
            JOIN salles      s ON r.salle_id      = s.id
            JOIN utilisateurs u ON r.utilisateur_id = u.id
            WHERE r.date_reservation BETWEEN ? AND ?
              AND r.statut = 'VALIDEE'
            ORDER BY r.date_reservation, r.heure_debut
            """;

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Salle", "Date", "Début", "Fin", "Description", "Statut", "Créé par"});

        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(debut));
            ps.setDate(2, Date.valueOf(fin));
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String dateStr = rs.getDate("Date") != null
                    ? rs.getDate("Date").toLocalDate().format(dateFmt) : "";
                String debutStr = rs.getTime("Début") != null
                    ? rs.getTime("Début").toLocalTime().format(timeFmt) : "";
                String finStr = rs.getTime("Fin") != null
                    ? rs.getTime("Fin").toLocalTime().format(timeFmt) : "";
                rows.add(new String[]{
                        rs.getString("Salle"),
                        dateStr,
                        debutStr,
                        finStr,
                        rs.getString("Description") != null ? rs.getString("Description") : "",
                        rs.getString("Statut"),
                        rs.getString("Créé_par")
                });
            }

            // Écriture du fichier CSV
            try (FileWriter writer = new FileWriter(file)) {
                for (String[] row : rows) {
                    writer.append(String.join(";", row)).append("\n");
                }
                showAlert(Alert.AlertType.INFORMATION, "Succès",
                        "Export CSV terminé !\n\n" +
                                "Fichier créé : " + file.getAbsolutePath() + "\n\n" +
                                "→ Double-cliquez dessus pour l'ouvrir dans Excel.");
            }

        } catch (SQLException | IOException ex) {
            showAlert(Alert.AlertType.ERROR, "Erreur", ex.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}