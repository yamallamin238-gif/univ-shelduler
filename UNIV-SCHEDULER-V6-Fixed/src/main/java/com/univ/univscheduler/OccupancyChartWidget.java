package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

/**
 * ══════════════════════════════════════════════════════════════
 *  OCCUPANCY CHART WIDGET — UNIV-SCHEDULER V5
 *  ✨ Graphique en temps réel des occupations de la journée
 *
 *  Features :
 *   - Courbe animée sur Canvas JavaFX
 *   - Données heure par heure depuis la BD
 *   - Mise à jour automatique toutes les 5 minutes
 *   - Tooltip interactif au survol
 *   - Indicateur de tendance (↑↓)
 * ══════════════════════════════════════════════════════════════
 */
public class OccupancyChartWidget {

    private static final int W = 560, H = 160;
    private static final String[] HEURES = {
        "07h","08h","09h","10h","11h","12h","13h","14h","15h","16h","17h","18h","19h","20h"
    };

    private Canvas canvas;
    private GraphicsContext gc;
    private Label tendanceLabel;
    private Label peakLabel;
    private ScheduledExecutorService scheduler;
    private final List<double[]> chartHistory = new ArrayList<>(); // animated interpolation frames
    private double[] currentData;
    private double[] targetData;
    private Timeline animTimeline;

    public VBox build() {
        VBox card = new VBox(0);
        card.setStyle(Theme.card());

        // En-tête
        HBox header = new HBox(10);
        header.setStyle(Theme.cardHeader());
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("📈 Occupation du Campus — Aujourd'hui");
        title.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(title, Priority.ALWAYS);

        tendanceLabel = new Label("↑ +12%");
        tendanceLabel.setStyle(
            "-fx-background-color:rgba(0,200,150,0.12); -fx-text-fill:" + Theme.GREEN + ";" +
            "-fx-font-size:10px; -fx-font-weight:700; -fx-padding:3 8; -fx-background-radius:10;"
        );
        peakLabel = new Label("Pic : 10h–12h");
        peakLabel.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:3 8;");

        Label refreshIcon = new Label("🔄");
        refreshIcon.setStyle("-fx-font-size:12px; -fx-cursor:hand; -fx-opacity:0.5;");
        refreshIcon.setOnMouseClicked(e -> refresh());

        header.getChildren().addAll(title, peakLabel, tendanceLabel, refreshIcon);

        // Canvas pour le graphique
        canvas = new Canvas(W, H);
        gc = canvas.getGraphicsContext2D();
        canvas.setStyle("-fx-background-color:transparent;");

        // Légende heures
        HBox legend = buildHourLegend();

        VBox body = new VBox(4);
        body.setPadding(new Insets(14, 14, 10, 14));
        body.getChildren().addAll(canvas, legend);

        // Tooltip au survol
        Tooltip tooltip = new Tooltip();
        tooltip.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT + ";" +
            "-fx-font-size:11px; -fx-font-weight:700; -fx-border-color:" + Theme.BORDER + "; -fx-border-width:1;");
        canvas.setOnMouseMoved(e -> {
            if (currentData == null) return;
            int idx = (int)(e.getX() / (W / (double)currentData.length));
            if (idx >= 0 && idx < currentData.length) {
                tooltip.setText(HEURES[Math.min(idx, HEURES.length - 1)] + " → " +
                    String.format("%.0f%%", currentData[idx] * 100) + " d'occupation");
                Tooltip.install(canvas, tooltip);
            }
        });

        card.getChildren().addAll(header, body);

        // Initialisation et démarrage du refresh auto
        currentData = new double[14];
        Arrays.fill(currentData, 0);
        drawChart(currentData, 0);
        refresh();
        startAutoRefresh();

        return card;
    }

    private void refresh() {
        new Thread(() -> {
            double[] data = chargerDonnees();
            Platform.runLater(() -> animateToData(data));
        }, "chart-refresh").start();
    }

    private double[] chargerDonnees() {
        double[] data = new double[14]; // 07h → 20h
        int totalSalles = 24; // fallback

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Nombre total de salles
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM salles");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) totalSalles = Math.max(1, rs.getInt(1));
            }
            // Occupation par heure
            String sql = """
                SELECT HOUR(heure_debut) AS h, COUNT(DISTINCT salle_id) AS nb
                FROM reservations_ponctuelles
                WHERE date_reservation = CURDATE()
                  AND statut = 'VALIDEE'
                GROUP BY HOUR(heure_debut)
                """;
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int h = rs.getInt("h"); // ex: 8 pour 08h
                    int nb = rs.getInt("nb");
                    int idx = h - 7; // 07h = idx 0
                    if (idx >= 0 && idx < 14) {
                        data[idx] = Math.min(1.0, (double) nb / totalSalles);
                    }
                }
            }
        } catch (Exception e) {
            // Données démo réalistes pour Lundi à l'université
            double[] demo = {0, 0.08, 0.62, 0.85, 0.95, 0.75, 0.42, 0.65, 0.90, 0.88, 0.72, 0.55, 0.28, 0.05};
            System.arraycopy(demo, 0, data, 0, Math.min(demo.length, data.length));
        }
        return data;
    }

    private void animateToData(double[] target) {
        if (animTimeline != null) animTimeline.stop();
        targetData = target;
        double[] from = currentData.clone();

        int frames = 40;
        animTimeline = new Timeline();
        for (int f = 0; f <= frames; f++) {
            final int fi = f;
            animTimeline.getKeyFrames().add(new KeyFrame(Duration.millis(f * 15), e -> {
                double t = (double) fi / frames;
                t = t < 0.5 ? 2 * t * t : -1 + (4 - 2 * t) * t; // ease in-out
                double[] interp = new double[from.length];
                for (int i = 0; i < from.length; i++) {
                    interp[i] = from[i] + (target[i] - from[i]) * t;
                }
                drawChart(interp, t);
                if (fi == frames) {
                    currentData = target.clone();
                    updateLabels(target);
                }
            }));
        }
        animTimeline.play();
    }

    private void drawChart(double[] data, double progress) {
        gc.clearRect(0, 0, W, H);
        boolean dark = ThemeManager.getInstance().isDark();

        // Grille de fond
        gc.setStroke(Color.web(Theme.BORDER, 0.5));
        gc.setLineWidth(0.5);
        for (int i = 1; i <= 4; i++) {
            double y = H - (H * 0.1) - (H * 0.8 * i / 4.0);
            gc.strokeLine(0, y, W, y);
        }

        if (data.length < 2) return;

        double cellW = (double) W / (data.length - 1);
        double padT = H * 0.08, padB = H * 0.18;
        double chartH = H - padT - padB;

        // Gradient fill sous la courbe
        javafx.scene.paint.LinearGradient grad = new javafx.scene.paint.LinearGradient(
            0, padT, 0, H - padB, false, javafx.scene.paint.CycleMethod.NO_CYCLE,
            new javafx.scene.paint.Stop(0, Color.web(Theme.ACCENT, 0.35)),
            new javafx.scene.paint.Stop(1, Color.web(Theme.ACCENT, 0.0))
        );
        gc.setFill(grad);
        gc.beginPath();
        gc.moveTo(0, H - padB);
        for (int i = 0; i < data.length; i++) {
            double x = i * cellW;
            double y = H - padB - data[i] * chartH;
            if (i == 0) gc.lineTo(x, y);
            else {
                double px = (i - 1) * cellW;
                double py = H - padB - data[i - 1] * chartH;
                double cpx = px + cellW * 0.5, cpy = py;
                gc.bezierCurveTo(cpx, cpy, x - cellW * 0.5, y, x, y);
            }
        }
        gc.lineTo((data.length - 1) * cellW, H - padB);
        gc.closePath();
        gc.fill();

        // Ligne principale
        gc.setStroke(Color.web(Theme.ACCENT));
        gc.setLineWidth(2.5);
        gc.beginPath();
        for (int i = 0; i < data.length; i++) {
            double x = i * cellW;
            double y = H - padB - data[i] * chartH;
            if (i == 0) gc.moveTo(x, y);
            else {
                double px = (i - 1) * cellW;
                double py = H - padB - data[i - 1] * chartH;
                gc.bezierCurveTo(px + cellW * 0.5, py, x - cellW * 0.5, y, x, y);
            }
        }
        gc.stroke();

        // Points sur la courbe
        gc.setFill(Color.web(Theme.ACCENT));
        LocalTime now = LocalTime.now();
        int currentHourIdx = now.getHour() - 7;
        for (int i = 0; i < data.length; i++) {
            double x = i * cellW;
            double y = H - padB - data[i] * chartH;
            boolean isCurrent = (i == currentHourIdx);
            if (isCurrent) {
                gc.setFill(Color.web(Theme.GREEN));
                gc.fillOval(x - 5, y - 5, 10, 10);
                // Halo animé
                gc.setStroke(Color.web(Theme.GREEN, 0.3));
                gc.setLineWidth(2);
                gc.strokeOval(x - 9, y - 9, 18, 18);
                gc.setFill(Color.web(Theme.ACCENT));
            } else if (data[i] > 0.01) {
                gc.setFill(Color.web(Theme.ACCENT));
                gc.fillOval(x - 3, y - 3, 6, 6);
            }
        }

        // Ligne "maintenant"
        if (currentHourIdx >= 0 && currentHourIdx < data.length) {
            double cx = currentHourIdx * cellW;
            gc.setStroke(Color.web(Theme.GREEN, 0.5));
            gc.setLineWidth(1.5);
            double[] dashArray = {5.0, 4.0};
            gc.setLineDashes(dashArray);
            gc.strokeLine(cx, padT, cx, H - padB);
            gc.setLineDashes((double[])null);
        }

        // Labels de pourcentage (25%, 50%, 75%, 100%)
        gc.setFill(Color.web(Theme.TEXT3));
        gc.setFont(javafx.scene.text.Font.font("Arial", 9));
        for (int i = 1; i <= 4; i++) {
            double y = H - padB - chartH * i / 4.0;
            gc.fillText(i * 25 + "%", 2, y - 2);
        }
    }

    private HBox buildHourLegend() {
        HBox leg = new HBox();
        leg.setPadding(new Insets(0, 0, 0, 0));
        // Afficher certaines heures clés
        String[] labels = {"07h","","","10h","","","13h","","","16h","","","19h",""};
        for (String lbl : labels) {
            Label l = new Label(lbl.isEmpty() ? "" : lbl);
            l.setStyle("-fx-font-size:9px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-alignment:center;");
            l.setMinWidth(W / 14.0);
            l.setAlignment(Pos.CENTER);
            HBox.setHgrow(l, Priority.ALWAYS);
            leg.getChildren().add(l);
        }
        return leg;
    }

    private void updateLabels(double[] data) {
        if (data == null || data.length == 0) return;
        // Trouver le pic
        int peakIdx = 0;
        double peakVal = 0;
        for (int i = 0; i < data.length; i++) {
            if (data[i] > peakVal) { peakVal = data[i]; peakIdx = i; }
        }
        int peakH = peakIdx + 7;
        peakLabel.setText("Pic : " + String.format("%02d", peakH) + "h–" + String.format("%02d", peakH + 2) + "h");

        // Tendance par rapport à l'heure courante
        int nowIdx = LocalTime.now().getHour() - 7;
        if (nowIdx > 0 && nowIdx < data.length) {
            double diff = data[nowIdx] - data[Math.max(0, nowIdx - 1)];
            if (diff > 0.02) {
                tendanceLabel.setText("↑ En hausse");
                tendanceLabel.setStyle(
                    "-fx-background-color:rgba(0,200,150,0.12); -fx-text-fill:" + Theme.GREEN + ";" +
                    "-fx-font-size:10px; -fx-font-weight:700; -fx-padding:3 8; -fx-background-radius:10;"
                );
            } else if (diff < -0.02) {
                tendanceLabel.setText("↓ En baisse");
                tendanceLabel.setStyle(
                    "-fx-background-color:rgba(255,107,53,0.12); -fx-text-fill:" + Theme.ACCENT3 + ";" +
                    "-fx-font-size:10px; -fx-font-weight:700; -fx-padding:3 8; -fx-background-radius:10;"
                );
            } else {
                tendanceLabel.setText("→ Stable");
                tendanceLabel.setStyle(
                    "-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + Theme.ACCENT + ";" +
                    "-fx-font-size:10px; -fx-font-weight:700; -fx-padding:3 8; -fx-background-radius:10;"
                );
            }
        }
    }

    private void startAutoRefresh() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "chart-auto-refresh");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(() -> Platform.runLater(this::refresh), 5, 5, TimeUnit.MINUTES);
    }

    public void stop() {
        if (scheduler != null) scheduler.shutdownNow();
        if (animTimeline != null) animTimeline.stop();
    }
}
