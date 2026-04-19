package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.sql.*;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import com.univ.univscheduler.Theme;

/**
 * UNIV-SCHEDULER — StatisticsPage (corrigée)
 *
 * CORRECTIONS :
 *   - Toutes les requêtes utilisaient la table `creneaux` qui n'existe PAS dans ce schéma.
 *     La vraie table est `reservations_ponctuelles` avec les colonnes :
 *       salle_id, date_reservation, heure_debut, heure_fin, duree (minutes), statut = 'VALIDEE'
 *   - Le JOIN sur salles passe par salle_id → salles.id (et non salle_numero → salles.numero)
 *   - Le taux global est calculé via SUM(duree) en minutes (pas TIMESTAMPDIFF sur date_debut/date_fin)
 *   - statut filtre sur 'VALIDEE' (et non 'VALIDE')
 */
public class StatisticsPage extends Stage {

    public StatisticsPage() {
        setTitle("Statistiques UNIV-SCHEDULER");
        setWidth(1300);
        setHeight(900);
        centerOnScreen();

        VBox root = new VBox(40);
        root.setPadding(new Insets(50));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label titre = new Label("Tableau de bord statistique — Occupation des salles");
        titre.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill:" + Theme.TEXT + ";");

        // Taux global
        double tauxGlobal = calculateTauxOccupationGlobal();
        Label lblGlobal = new Label(String.format("Taux d'occupation global (30 jours) : %.1f%%", tauxGlobal * 100));
        lblGlobal.setStyle("-fx-font-size: 26px; -fx-font-weight: 700; -fx-text-fill: #1e293b;");

        // Conteneur pour les 3 graphiques
        HBox graphsBox = new HBox(40);
        graphsBox.setAlignment(Pos.CENTER);

        // 1. BarChart — Top 5 salles les plus réservées
        VBox barBox = new VBox(15);
        barBox.setAlignment(Pos.CENTER);
        Label lblBar = new Label("Top 5 salles les plus utilisées");
        lblBar.setStyle("-fx-font-size: 20px; -fx-font-weight: 700;");
        BarChart<String, Number> barChart = createBarChartTopSalles();
        barChart.setPrefSize(550, 450);
        barBox.getChildren().addAll(lblBar, barChart);

        // 2. PieChart — Répartition par type de salle
        VBox pieTypeBox = new VBox(15);
        pieTypeBox.setAlignment(Pos.CENTER);
        Label lblPieType = new Label("Répartition par type de salle");
        lblPieType.setStyle("-fx-font-size: 20px; -fx-font-weight: 700;");
        PieChart pieType = createPieChartByTypeSalle();
        pieType.setPrefSize(550, 450);
        pieTypeBox.getChildren().addAll(lblPieType, pieType);

        // 3. BarChart — Salles critiques (surchargées / sous-utilisées)
        VBox criticalBox = new VBox(15);
        criticalBox.setAlignment(Pos.CENTER);
        Label lblCritical = new Label("Salles critiques (30 jours)");
        lblCritical.setStyle("-fx-font-size: 20px; -fx-font-weight: 700;");
        BarChart<String, Number> criticalChart = createBarChartSallesCritiques();
        criticalChart.setPrefSize(550, 450);
        criticalBox.getChildren().addAll(lblCritical, criticalChart);

        graphsBox.getChildren().addAll(barBox, pieTypeBox, criticalBox);
        root.getChildren().addAll(titre, lblGlobal, graphsBox);
        setScene(new Scene(root));
    }

    // ════ TAUX GLOBAL ════
    // SUM(duree en minutes) / (nb_salles × 12h/jour × 30 jours × 60 min)
    private double calculateTauxOccupationGlobal() {
        int totalMinutesReservees = 0;
        int totalMinutesPossibles = 0;

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Nombre de salles disponibles
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM salles WHERE statut = 'Disponible'")) {
                if (rs.next()) {
                    int nbSalles = rs.getInt(1);
                    totalMinutesPossibles = nbSalles * 12 * 60 * 30; // 12h × 60min × 30 jours
                }
            }
            // Total des minutes de réservations validées sur 30 jours
            String sql = """
                SELECT COALESCE(SUM(duree), 0) AS total_min
                FROM reservations_ponctuelles
                WHERE statut = 'VALIDEE'
                  AND date_reservation >= ?
                """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setDate(1, Date.valueOf(LocalDate.now().minusDays(30)));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) totalMinutesReservees = rs.getInt("total_min");
                }
            }
        } catch (SQLException e) {
            System.err.println("[StatisticsPage] Taux global : " + e.getMessage());
        }

        return totalMinutesPossibles > 0
            ? (double) totalMinutesReservees / totalMinutesPossibles
            : 0.0;
    }

    // ════ TOP 5 SALLES ════
    private BarChart<String, Number> createBarChartTopSalles() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Salles");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Nombre de réservations");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Top 5 salles les plus utilisées (30 jours)");
        chart.setLegendVisible(false);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (Map.Entry<String, Integer> e : getTopSalles().entrySet()) {
            XYChart.Data<String, Number> dp = new XYChart.Data<>(e.getKey(), e.getValue());
            series.getData().add(dp);
            // Le tooltip doit être installé après que le nœud est ajouté au scène
            dp.nodeProperty().addListener((obs, o, node) -> {
                if (node != null)
                    Tooltip.install(node, new Tooltip(e.getKey() + " : " + e.getValue() + " réservations"));
            });
        }
        chart.getData().add(series);
        return chart;
    }

    private Map<String, Integer> getTopSalles() {
        Map<String, Integer> data = new LinkedHashMap<>();
        // Utilise reservations_ponctuelles.salle_id → JOIN salles.id
        String sql = """
            SELECT s.numero AS salle_numero, COUNT(r.id) AS nb
            FROM reservations_ponctuelles r
            JOIN salles s ON r.salle_id = s.id
            WHERE r.statut = 'VALIDEE'
              AND r.date_reservation >= ?
            GROUP BY s.id, s.numero
            ORDER BY nb DESC
            LIMIT 5
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(LocalDate.now().minusDays(30)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    data.put(rs.getString("salle_numero"), rs.getInt("nb"));
            }
        } catch (SQLException e) {
            System.err.println("[StatisticsPage] Top salles : " + e.getMessage());
            // BD inaccessible — aucune donnée fictive
        }
        return data;
    }

    // ════ CAMEMBERT PAR TYPE ════
    private PieChart createPieChartByTypeSalle() {
        PieChart pie = new PieChart();
        pie.setTitle("Répartition des réservations par type de salle (30 jours)");
        pie.setLegendVisible(true);

        for (Map.Entry<String, Integer> e : getReservationsByTypeSalle().entrySet()) {
            PieChart.Data slice = new PieChart.Data(e.getKey() + " (" + e.getValue() + ")", e.getValue());
            pie.getData().add(slice);
            slice.nodeProperty().addListener((obs, o, node) -> {
                if (node != null)
                    Tooltip.install(node, new Tooltip(e.getKey() + " : " + e.getValue() + " réservations"));
            });
        }
        return pie;
    }

    private Map<String, Integer> getReservationsByTypeSalle() {
        Map<String, Integer> data = new LinkedHashMap<>();
        // JOIN via salle_id → salles.id → salles.type_salle
        String sql = """
            SELECT s.type_salle, COUNT(r.id) AS nb
            FROM reservations_ponctuelles r
            JOIN salles s ON r.salle_id = s.id
            WHERE r.statut = 'VALIDEE'
              AND r.date_reservation >= ?
            GROUP BY s.type_salle
            ORDER BY nb DESC
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(LocalDate.now().minusDays(30)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    data.put(rs.getString("type_salle"), rs.getInt("nb"));
            }
        } catch (SQLException e) {
            System.err.println("[StatisticsPage] Répart. type : " + e.getMessage());
            // BD inaccessible — aucune donnée fictive
        }
        return data;
    }

    // ════ SALLES CRITIQUES ════
    private BarChart<String, Number> createBarChartSallesCritiques() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Salles critiques");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Taux d'occupation (%)");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Salles surchargées ou sous-utilisées (30 jours)");
        chart.setLegendVisible(false);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (Map.Entry<String, Double> e : getSallesCritiques().entrySet()) {
            double pct = e.getValue() * 100;
            XYChart.Data<String, Number> dp = new XYChart.Data<>(e.getKey(), pct);
            series.getData().add(dp);
            dp.nodeProperty().addListener((obs, o, node) -> {
                if (node != null)
                    Tooltip.install(node, new Tooltip(e.getKey() + " : " + String.format("%.1f%%", pct)));
            });
        }
        chart.getData().add(series);
        return chart;
    }

    private Map<String, Double> getSallesCritiques() {
        Map<String, Double> data = new LinkedHashMap<>();
        // SUM(duree en min) par salle / (12h × 60min × 30j) = taux d'occupation
        String sql = """
            SELECT s.numero AS salle_numero,
                   COALESCE(SUM(r.duree), 0) AS total_min
            FROM salles s
            LEFT JOIN reservations_ponctuelles r
                   ON r.salle_id = s.id
                  AND r.statut = 'VALIDEE'
                  AND r.date_reservation >= ?
            GROUP BY s.id, s.numero
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(LocalDate.now().minusDays(30)));
            try (ResultSet rs = ps.executeQuery()) {
                int capaciteMax = 12 * 60 * 30; // 12h × 60min × 30 jours
                while (rs.next()) {
                    String salle = rs.getString("salle_numero");
                    int minutes  = rs.getInt("total_min");
                    double taux  = (double) minutes / capaciteMax;
                    // Surchargée > 80% OU sous-utilisée < 20%
                    if (taux > 0.8 || taux < 0.2) {
                        data.put(salle + " (" + String.format("%.0f%%", taux * 100) + ")", taux);
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[StatisticsPage] Salles critiques : " + e.getMessage());
            // BD inaccessible — aucune donnée fictive
        }
        return data;
    }
}
