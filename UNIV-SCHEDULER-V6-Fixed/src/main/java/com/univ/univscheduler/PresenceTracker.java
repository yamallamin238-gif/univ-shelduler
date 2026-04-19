package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

/**
 * ══════════════════════════════════════════════════════════════
 *  PRESENCE TRACKER — UNIV-SCHEDULER V5
 *  ✨ Indicateur de présence collaborative en temps réel
 *
 *  Affiche qui est connecté en ce moment et ce qu'il fait :
 *   - Avatars animés des utilisateurs actifs
 *   - Statut d'activité ("consulte l'emploi du temps", "génère...")
 *   - Dernier ping toutes les 30s en BD
 *   - Badge "N personnes en ligne"
 * ══════════════════════════════════════════════════════════════
 */
public class PresenceTracker {

    private static ScheduledExecutorService pingScheduler;
    private static final String[] ACTIVITY_MESSAGES = {
        "consulte l'emploi du temps",
        "gère les réservations",
        "analyse les conflits",
        "génère un planning",
        "consulte les notifications",
        "utilise UNIV-AI",
        "exporte les données"
    };

    /** Démarre le heartbeat de présence en BD */
    public static void startPresence(int userId, String activite) {
        stopPresence();
        pingPresence(userId, activite);
        pingScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "presence-ping");
            t.setDaemon(true);
            return t;
        });
        pingScheduler.scheduleAtFixedRate(
            () -> pingPresence(userId, activite), 30, 30, TimeUnit.SECONDS);
    }

    public static void stopPresence() {
        if (pingScheduler != null && !pingScheduler.isShutdown()) {
            pingScheduler.shutdownNow();
        }
    }

    private static void pingPresence(int userId, String activite) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                 "INSERT INTO presence_utilisateurs (utilisateur_id, activite, last_ping) " +
                 "VALUES (?, ?, NOW()) ON DUPLICATE KEY UPDATE activite=?, last_ping=NOW()")) {
            ps.setInt(1, userId);
            ps.setString(2, activite);
            ps.setString(3, activite);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    /** Construit le widget de présence collaborative */
    public static HBox buildPresenceWidget(int currentUserId) {
        HBox widget = new HBox(6);
        widget.setAlignment(Pos.CENTER_LEFT);
        widget.setPadding(new Insets(8, 16, 8, 16));
        widget.setStyle(
            "-fx-background-color:" + Theme.SURFACE2 + ";" +
            "-fx-background-radius:12; -fx-border-color:" + Theme.BORDER + ";" +
            "-fx-border-radius:12; -fx-border-width:1;"
        );

        Label dot = new Label("●");
        dot.setStyle("-fx-font-size:8px; -fx-text-fill:" + Theme.GREEN + ";");
        FadeTransition pulse = new FadeTransition(Duration.millis(1000), dot);
        pulse.setFromValue(0.3); pulse.setToValue(1.0);
        pulse.setCycleCount(Timeline.INDEFINITE); pulse.setAutoReverse(true);
        pulse.play();

        Label countLabel = new Label("…");
        countLabel.setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");

        HBox avatarsBox = new HBox(-8);
        avatarsBox.setAlignment(Pos.CENTER_LEFT);

        Label infoLabel = new Label("en ligne maintenant");
        infoLabel.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");

        widget.getChildren().addAll(dot, avatarsBox, countLabel, infoLabel);

        // Refresh toutes les 20s
        Timeline refresh = new Timeline(new KeyFrame(Duration.millis(1), e -> refreshPresence(currentUserId, countLabel, avatarsBox)));
        refresh.setCycleCount(1);
        refresh.play();

        Timeline autoRefresh = new Timeline(new KeyFrame(Duration.seconds(20),
            e -> refreshPresence(currentUserId, countLabel, avatarsBox)));
        autoRefresh.setCycleCount(Timeline.INDEFINITE);
        autoRefresh.play();

        return widget;
    }

    private static void refreshPresence(int currentUserId, Label countLabel, HBox avatarsBox) {
        new Thread(() -> {
            List<PresenceUser> users = chargerUsersActifs();
            Platform.runLater(() -> {
                countLabel.setText(users.size() + " utilisateur" + (users.size() > 1 ? "s" : ""));
                avatarsBox.getChildren().clear();
                int shown = 0;
                for (PresenceUser u : users) {
                    if (shown >= 4) break;
                    Label av = new Label(u.initials);
                    boolean isMe = (u.id == currentUserId);
                    av.setStyle(
                        "-fx-background-color:" + (isMe ? Theme.ACCENT : Theme.ACCENT2) + ";" +
                        "-fx-text-fill:white; -fx-font-size:10px; -fx-font-weight:900;" +
                        "-fx-min-width:28; -fx-min-height:28; -fx-max-width:28; -fx-max-height:28;" +
                        "-fx-background-radius:14; -fx-alignment:center;" +
                        "-fx-border-color:white; -fx-border-width:2; -fx-border-radius:14;"
                    );
                    Tooltip.install(av, new Tooltip(u.nom + "\n" + u.activite));
                    avatarsBox.getChildren().add(av);
                    shown++;
                }
                if (users.size() > 4) {
                    Label more = new Label("+" + (users.size() - 4));
                    more.setStyle(
                        "-fx-background-color:" + Theme.SURFACE + ";" +
                        "-fx-text-fill:" + Theme.TEXT3 + "; -fx-font-size:9px; -fx-font-weight:700;" +
                        "-fx-min-width:28; -fx-min-height:28; -fx-max-width:28; -fx-max-height:28;" +
                        "-fx-background-radius:14; -fx-alignment:center;" +
                        "-fx-border-color:" + Theme.BORDER + "; -fx-border-width:2; -fx-border-radius:14;"
                    );
                    avatarsBox.getChildren().add(more);
                }
            });
        }, "presence-refresh").start();
    }

    private static List<PresenceUser> chargerUsersActifs() {
        List<PresenceUser> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                 "SELECT p.utilisateur_id, u.nom, u.prenom, u.role, p.activite " +
                 "FROM presence_utilisateurs p " +
                 "JOIN utilisateurs u ON u.id = p.utilisateur_id " +
                 "WHERE p.last_ping >= DATE_SUB(NOW(), INTERVAL 2 MINUTE) " +
                 "ORDER BY p.last_ping DESC LIMIT 10");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                PresenceUser u = new PresenceUser();
                u.id = rs.getInt("utilisateur_id");
                u.nom = rs.getString("prenom") + " " + rs.getString("nom").substring(0, 1) + ".";
                u.activite = rs.getString("activite");
                String p = rs.getString("prenom");
                String n = rs.getString("nom");
                u.initials = ((p != null && !p.isEmpty() ? p.substring(0,1) : "?") +
                              (n != null && !n.isEmpty() ? n.substring(0,1) : "")).toUpperCase();
                list.add(u);
            }
        } catch (Exception e) {
            // Fallback : afficher les derniers utilisateurs actifs depuis logs_activite
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                     "SELECT DISTINCT u.id, u.prenom, u.nom, u.role, l.action " +
                     "FROM logs_activite l JOIN utilisateurs u ON l.utilisateur_id = u.id " +
                     "WHERE l.created_at >= NOW() - INTERVAL 1 DAY " +
                     "ORDER BY l.created_at DESC LIMIT 4");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PresenceUser u = new PresenceUser();
                    u.id = rs.getInt("id");
                    String p = rs.getString("prenom"), n = rs.getString("nom");
                    u.initials = ((p!=null&&!p.isEmpty()?p.substring(0,1):"") +
                                  (n!=null&&!n.isEmpty()?n.substring(0,1):"")).toUpperCase();
                    u.nom = p + " " + n;
                    u.activite = rs.getString("action").replace("_", " ").toLowerCase();
                    list.add(u);
                }
            } catch (Exception ignored) {}
        }
        return list;
    }

    static class PresenceUser {
        int id;
        String initials, nom, activite;
    }
}
