package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.*;

/**
 * ══════════════════════════════════════════════════════════════
 *  UNIV-SCHEDULER — Widget Live Occupation
 *  Mise à jour automatique toutes les 30s (sans rechargement de page)
 *  Affiche en temps réel quelles salles sont occupées/libres
 * ══════════════════════════════════════════════════════════════
 */
public class LiveDashboardWidget {

    private VBox container;
    private VBox roomGrid;
    private Label lastUpdateLabel;
    private Label totalOccLabel;
    private Label tauxLabel;
    private ScheduledExecutorService scheduler;
    private final Timeline pulseTimeline;

    public LiveDashboardWidget() {
        pulseTimeline = new Timeline();
    }

    public VBox build() {
        container = new VBox(0);
        container.setStyle(Theme.card());

        // En-tête avec indicateur LIVE
        HBox header = new HBox(10);
        header.setStyle(Theme.cardHeader());
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("🏛️ Occupation en direct");
        title.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(title, Priority.ALWAYS);

        // Badge LIVE animé
        HBox liveBadge = new HBox(5);
        liveBadge.setAlignment(Pos.CENTER);
        liveBadge.setStyle(
            "-fx-background-color:rgba(0,200,150,0.12); -fx-background-radius:20;" +
            "-fx-border-color:rgba(0,200,150,0.3); -fx-border-radius:20; -fx-border-width:1;" +
            "-fx-padding:3 10;"
        );
        Label liveDot = new Label("●");
        liveDot.setStyle("-fx-font-size:7px; -fx-text-fill:" + Theme.GREEN + ";");
        // Animation de pulsation
        FadeTransition ft = new FadeTransition(Duration.millis(900), liveDot);
        ft.setFromValue(0.3); ft.setToValue(1.0); ft.setCycleCount(Timeline.INDEFINITE); ft.setAutoReverse(true);
        ft.play();
        Label liveText = new Label("EN DIRECT");
        liveText.setStyle("-fx-font-size:9px; -fx-font-weight:800; -fx-text-fill:" + Theme.GREEN + ";");
        liveBadge.getChildren().addAll(liveDot, liveText);

        // Taux global
        tauxLabel = new Label("—%");
        tauxLabel.setStyle("-fx-font-size:18px; -fx-font-weight:900; -fx-text-fill:" + Theme.ACCENT + ";");

        Label tauxSub = new Label("occupé");
        tauxSub.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
        VBox tauxBox = new VBox(1, tauxLabel, tauxSub);
        tauxBox.setAlignment(Pos.CENTER);

        // Dernier refresh
        lastUpdateLabel = new Label("Mise à jour…");
        lastUpdateLabel.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");

        Button btnRefresh = new Button("↻");
        btnRefresh.setStyle(
            "-fx-background-color:transparent; -fx-text-fill:" + Theme.TEXT3 + ";" +
            "-fx-font-size:14px; -fx-cursor:hand; -fx-padding:0 4;"
        );
        btnRefresh.setOnMouseEntered(e -> btnRefresh.setStyle("-fx-background-color:transparent; -fx-text-fill:" + Theme.ACCENT + "; -fx-font-size:14px; -fx-cursor:hand; -fx-padding:0 4;"));
        btnRefresh.setOnMouseExited(e -> btnRefresh.setStyle("-fx-background-color:transparent; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-size:14px; -fx-cursor:hand; -fx-padding:0 4;"));
        btnRefresh.setOnAction(e -> {
            RotateTransition rt = new RotateTransition(Duration.millis(400), btnRefresh);
            rt.setByAngle(360); rt.play();
            refresh();
        });

        header.getChildren().addAll(title, lastUpdateLabel, btnRefresh, liveBadge, tauxBox);

        // Grille de salles
        roomGrid = new VBox(0);

        // KPI bar rapide
        HBox kpiBar = buildKpiBar();
        kpiBar.setPadding(new Insets(8, 14, 8, 14));
        kpiBar.setStyle("-fx-border-color:transparent transparent " + Theme.BORDER + " transparent; -fx-border-width:0 0 1 0;");

        ScrollPane scroll = new ScrollPane(roomGrid);
        scroll.setStyle("-fx-background-color:transparent; -fx-background:transparent;");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMaxHeight(250);

        container.getChildren().addAll(header, kpiBar, scroll);

        // Démarrer le polling automatique toutes les 30 secondes
        startAutoRefresh();
        refresh();

        return container;
    }

    private HBox buildKpiBar() {
        HBox bar = new HBox(0);
        totalOccLabel = new Label("Chargement…");
        totalOccLabel.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT2 + ";");
        bar.getChildren().add(totalOccLabel);
        return bar;
    }

    private void refresh() {
        lastUpdateLabel.setText("⏳ Mise à jour…");
        new Thread(() -> {
            List<RoomStatus> rooms = new ArrayList<>();
            int totalSalles = 0, occupees = 0;

            try (Connection conn = DatabaseConnection.getConnection()) {
                // Occupation en temps réel (cours en cours maintenant)
                LocalTime now = LocalTime.now();
                String sql = """
                    SELECT s.id, s.numero, s.type_salle, s.capacite, s.statut,
                           (SELECT COUNT(*) FROM reservations_ponctuelles r
                            WHERE r.salle_id = s.id AND r.statut = 'VALIDEE'
                            AND r.date_reservation = CURDATE()
                            AND r.heure_debut <= CURTIME() AND r.heure_fin >= CURTIME()) AS en_cours,
                           (SELECT COUNT(*) FROM reservations_ponctuelles r
                            WHERE r.salle_id = s.id AND r.statut = 'VALIDEE'
                            AND r.date_reservation = CURDATE()
                            AND r.heure_debut > CURTIME()) AS a_venir
                    FROM salles s
                    ORDER BY s.type_salle, s.numero
                    LIMIT 20
                    """;
                try (PreparedStatement ps = conn.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        totalSalles++;
                        boolean isOccupied = rs.getInt("en_cours") > 0;
                        if (isOccupied) occupees++;
                        rooms.add(new RoomStatus(
                            rs.getString("numero"),
                            rs.getString("type_salle"),
                            rs.getInt("capacite"),
                            isOccupied,
                            rs.getInt("a_venir") > 0,
                            rs.getString("statut")
                        ));
                    }
                }
            } catch (Exception e) {
                System.err.println("[LiveDashboard] BD inaccessible : " + e.getMessage());
                // BD inaccessible — liste vide, pas de données fictives
                totalSalles = 0;
                occupees = 0;
            }

            final List<RoomStatus> finalRooms = rooms;
            final int fTotal = totalSalles, fOcc = occupees;
            final String timestamp = "Mis à jour à " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));

            Platform.runLater(() -> {
                updateRoomGrid(finalRooms);
                int pct = fTotal > 0 ? (int)(100.0 * fOcc / fTotal) : 0;
                tauxLabel.setText(pct + "%");
                String color = pct > 70 ? Theme.RED : pct > 40 ? Theme.YELLOW : Theme.GREEN;
                tauxLabel.setStyle("-fx-font-size:18px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
                totalOccLabel.setText(
                    "  🔴 " + fOcc + " occupée" + (fOcc > 1 ? "s" : "") +
                    "   🟢 " + (fTotal - fOcc) + " disponible" + ((fTotal - fOcc) > 1 ? "s" : "") +
                    "   📊 Total : " + fTotal
                );
                lastUpdateLabel.setText(timestamp);
            });
        }, "live-refresh").start();
    }

    private void updateRoomGrid(List<RoomStatus> rooms) {
        roomGrid.getChildren().clear();
        for (RoomStatus r : rooms) {
            HBox row = buildRoomRow(r);
            roomGrid.getChildren().add(row);
        }
    }

    private HBox buildRoomRow(RoomStatus r) {
        HBox row = new HBox(12);
        row.setPadding(new Insets(7, 14, 7, 14));
        row.setAlignment(Pos.CENTER_LEFT);

        String statusColor = r.isOccupied ? Theme.RED : r.hasFuture ? Theme.YELLOW : Theme.GREEN;
        String statusText  = r.isOccupied ? "En cours" : r.hasFuture ? "Prévu" : "Libre";
        String statusIcon  = r.isOccupied ? "🔴" : r.hasFuture ? "🟡" : "🟢";

        Label statusDot = new Label(statusIcon);
        statusDot.setStyle("-fx-font-size:10px; -fx-min-width:16;");

        Label numlbl = new Label(r.numero);
        numlbl.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + "; -fx-min-width:80;");

        Label typeLbl = new Label(r.type);
        typeLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        HBox.setHgrow(typeLbl, Priority.ALWAYS);

        Label capLbl = new Label("👥 " + r.capacite);
        capLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-min-width:50;");

        Label statLbl = new Label(statusText);
        statLbl.setStyle(
            "-fx-font-size:10px; -fx-font-weight:700; -fx-text-fill:" + statusColor + ";" +
            "-fx-padding:2 8; -fx-background-color:" + statusColor.replace(")", ",0.12)").replace("rgb(","rgba(") + ";" +
            "-fx-background-radius:8;"
        );

        row.getChildren().addAll(statusDot, numlbl, typeLbl, capLbl, statLbl);

        // Hover
        row.setOnMouseEntered(e -> row.setStyle("-fx-background-color:" + Theme.SURFACE2 + ";"));
        row.setOnMouseExited(e -> row.setStyle("-fx-background-color:transparent;"));

        return row;
    }

    private void startAutoRefresh() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "live-dashboard");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(() -> Platform.runLater(this::refresh), 30, 30, TimeUnit.SECONDS);
    }

    public void stop() {
        if (scheduler != null && !scheduler.isShutdown()) scheduler.shutdownNow();
    }

    private record RoomStatus(String numero, String type, int capacite,
                               boolean isOccupied, boolean hasFuture, String statut) {}

    private static class ArrayList<T> extends java.util.ArrayList<T> {}
}
