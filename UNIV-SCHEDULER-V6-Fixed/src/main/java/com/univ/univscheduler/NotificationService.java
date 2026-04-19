package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.application.Platform;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * UNIV-SCHEDULER — NotificationService
 * Service centralisé pour toutes les notifications.
 * Gère : lecture, envoi, marquage lu, suppression, polling temps réel.
 */
public class NotificationService {

    // ════ TYPES ════
    public enum Type { INFO, SUCCES, AVERTISSEMENT, ERREUR }

    // ════ DTO ════
    public static class Notification {
        public int    id;
        public int    utilisateurId;
        public String titre;
        public String message;
        public String type;
        public boolean lu;
        public String lien;
        public String createdAt;

        public String emoji() {
            return switch (type == null ? "INFO" : type) {
                case "SUCCES"        -> "✅";
                case "ERREUR"        -> "❌";
                case "AVERTISSEMENT" -> "⚠️";
                default              -> "ℹ️";
            };
        }
        public String couleur() {
            return switch (type == null ? "INFO" : type) {
                case "SUCCES"        -> Theme.GREEN;
                case "ERREUR"        -> Theme.RED;
                case "AVERTISSEMENT" -> Theme.ACCENT3;
                default              -> Theme.ACCENT;
            };
        }
        public String couleurBg() {
            return switch (type == null ? "INFO" : type) {
                case "SUCCES"        -> "rgba(0,200,150,0.08)";
                case "ERREUR"        -> "rgba(255,71,87,0.08)";
                case "AVERTISSEMENT" -> "rgba(255,107,53,0.08)";
                default              -> "rgba(61,126,255,0.08)";
            };
        }
    }

    // ════ POLLING ════
    private static ScheduledExecutorService scheduler;
    private static final List<Consumer<Integer>> listeners = new CopyOnWriteArrayList<>();
    private static int lastCount = -1;

    public static void startPolling(int userId) {
        stopPolling();
        listeners.clear(); // Évite l'accumulation de listeners fantômes entre sessions
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "notif-poll");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(() -> {
            int c = compterNonLus(userId);
            if (c != lastCount) {
                lastCount = c;
                Platform.runLater(() -> listeners.forEach(l -> l.accept(c)));
            }
        }, 0, 20, TimeUnit.SECONDS);
    }

    public static void stopPolling() {
        if (scheduler != null && !scheduler.isShutdown()) scheduler.shutdownNow();
        lastCount = -1;
        // Purge les listeners pour éviter les fuites mémoire entre sessions
        listeners.clear();
    }

    public static void addListener(Consumer<Integer> l)    { listeners.add(l); }
    public static void removeListener(Consumer<Integer> l) { listeners.remove(l); }

    public static void forceRefresh(int userId) {
        new Thread(() -> {
            int c = compterNonLus(userId);
            lastCount = c;
            Platform.runLater(() -> listeners.forEach(l -> l.accept(c)));
        }, "notif-refresh").start();
    }

    // ════ LECTURE ════
    public static List<Notification> charger(int userId) {
        List<Notification> list = new ArrayList<>();
        String sql = """
            SELECT id, utilisateur_id, titre, message, type, lu, lien,
                   DATE_FORMAT(created_at, '%d/%m/%Y à %H:%i') AS ts
            FROM notifications
            WHERE utilisateur_id = ?
            ORDER BY created_at DESC
            LIMIT 100
            """;
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Notification n = new Notification();
                    n.id            = rs.getInt("id");
                    n.utilisateurId = rs.getInt("utilisateur_id");
                    n.titre         = rs.getString("titre");
                    n.message       = rs.getString("message");
                    n.type          = rs.getString("type");
                    n.lu            = rs.getBoolean("lu");
                    n.lien          = rs.getString("lien");
                    n.createdAt     = rs.getString("ts");
                    list.add(n);
                }
            }
        } catch (SQLException e) {
            System.err.println("[NotifService] Lecture : " + e.getMessage());
            list.addAll(demoData(userId));
        }
        return list;
    }

    public static int compterNonLus(int userId) {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM notifications WHERE utilisateur_id=? AND lu=0")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            return 0;
        }
    }

    // ════ ENVOI ════
    public static boolean envoyer(int userId, String titre, String message, Type type) {
        return envoyer(userId, titre, message, type, null);
    }

    public static boolean envoyer(int userId, String titre, String message, Type type, String lien) {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO notifications (utilisateur_id, titre, message, type, lien) VALUES (?,?,?,?,?)")) {
            ps.setInt(1, userId);
            ps.setString(2, titre);
            ps.setString(3, message);
            ps.setString(4, type.name());
            ps.setString(5, lien);
            boolean ok = ps.executeUpdate() > 0;
            if (ok) forceRefresh(userId);
            return ok;
        } catch (SQLException e) {
            System.err.println("[NotifService] Envoi : " + e.getMessage());
            return false;
        }
    }

    /** Envoie à tous les utilisateurs d'un rôle */
    public static void envoyerARole(String role, String titre, String message, Type type) {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO notifications (utilisateur_id, titre, message, type) " +
                     "SELECT id, ?, ?, ? FROM utilisateurs WHERE role=?")) {
            ps.setString(1, titre);
            ps.setString(2, message);
            ps.setString(3, type.name());
            ps.setString(4, role);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[NotifService] Envoi rôle : " + e.getMessage());
        }
    }

    /**
     * Envoie une notification aux étudiants d'un groupe précis (via etudiants_groupe)
     * et aux enseignants dont un cours appartient à ce groupe.
     */
    public static void envoyerAGroupe(int groupeId, String titre, String message, Type type) {
        try (Connection c = DatabaseConnection.getConnection()) {
            // Étudiants du groupe
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO notifications (utilisateur_id, titre, message, type) " +
                    "SELECT eg.etudiant_id, ?, ?, ? FROM etudiants_groupe eg WHERE eg.groupe_id=?")) {
                ps.setString(1, titre); ps.setString(2, message);
                ps.setString(3, type.name()); ps.setInt(4, groupeId);
                ps.executeUpdate();
            }
            // Enseignants qui ont des cours dans ce groupe
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO notifications (utilisateur_id, titre, message, type) " +
                    "SELECT DISTINCT c.enseignant_id, ?, ?, ? FROM cours c " +
                    "WHERE c.groupe_id=? AND c.actif=1")) {
                ps.setString(1, titre); ps.setString(2, message);
                ps.setString(3, type.name()); ps.setInt(4, groupeId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.err.println("[NotifService] Envoi groupe " + groupeId + " : " + e.getMessage());
        }
    }

    /** Envoie à tous les utilisateurs */
    public static void envoyerATous(String titre, String message, Type type) {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO notifications (utilisateur_id, titre, message, type) " +
                     "SELECT id, ?, ?, ? FROM utilisateurs")) {
            ps.setString(1, titre);
            ps.setString(2, message);
            ps.setString(3, type.name());
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[NotifService] Envoi tous : " + e.getMessage());
        }
    }

    // ════ MARQUAGE / SUPPRESSION ════
    public static boolean marquerLu(int id) {
        return DatabaseConnection.update("UPDATE notifications SET lu=1 WHERE id=?", id) > 0;
    }

    public static boolean marquerTousLus(int userId) {
        int r = DatabaseConnection.update("UPDATE notifications SET lu=1 WHERE utilisateur_id=?", userId);
        forceRefresh(userId);
        return r >= 0;
    }

    public static boolean supprimer(int id) {
        return DatabaseConnection.update("DELETE FROM notifications WHERE id=?", id) > 0;
    }

    public static boolean supprimerTous(int userId) {
        int r = DatabaseConnection.update("DELETE FROM notifications WHERE utilisateur_id=?", userId);
        forceRefresh(userId);
        return r >= 0;
    }

    // ════ DÉMO (sans BD) ════
    private static List<Notification> demoData(int uid) {
        // [BUGFIX] Plus de notifications fictives — liste vide si BD inaccessible
        System.err.println("[NotificationService] BD inaccessible — liste vide pour uid=" + uid);
        return new ArrayList<>();
    }
}
