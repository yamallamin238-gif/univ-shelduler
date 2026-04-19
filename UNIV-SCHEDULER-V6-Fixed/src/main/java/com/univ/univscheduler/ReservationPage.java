package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

public class ReservationPage {
    private final HelloApplication app;
    public ReservationPage(HelloApplication app) { this.app = app; }

    public Pane build(Salle preselected) {
        VBox root = new VBox(24);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("📌 Nouvelle Réservation");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Réservez une salle pour un cours ou un événement");
        sub.setStyle(Theme.subtitle());

        VBox formCard = new VBox(0);
        formCard.setStyle(Theme.card());
        formCard.setMaxWidth(680);

        VBox fh = new VBox(2);
        fh.setStyle(Theme.cardHeader());
        fh.setPadding(new Insets(14,18,12,18));
        fh.getChildren().add(new Label("Informations de réservation") {{
            setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        }});

        VBox form = new VBox(16);
        form.setPadding(new Insets(20));

        ComboBox<String> salleCombo = new ComboBox<>();
        // Charger les salles depuis la BD (avec fallback démo)
        try (java.sql.Connection dbConn = com.univ.univscheduler.db.DatabaseConnection.getConnection();
             java.sql.ResultSet rsSalles = dbConn.createStatement().executeQuery(
                 "SELECT numero, capacite FROM salles WHERE statut='Disponible' ORDER BY numero")) {
            while (rsSalles.next())
                salleCombo.getItems().add(rsSalles.getString("numero") + " (" + rsSalles.getInt("capacite") + " pl.)");
        } catch (Exception ignored) {}
        if (salleCombo.getItems().isEmpty())
            salleCombo.getItems().addAll("Amphithéâtre A (200 pl.)","Amphithéâtre B (150 pl.)","Salle TD-01 (40 pl.)","Salle TD-02 (40 pl.)","Salle Info-1 (30 pl.)","Salle TP-01 (25 pl.)");
        if (preselected != null) salleCombo.setValue(preselected.getNumero() + " (" + preselected.getCapacite() + " pl.)");
        else if (!salleCombo.getItems().isEmpty()) salleCombo.setValue(salleCombo.getItems().get(0));
        salleCombo.setStyle(Theme.field()); salleCombo.setMaxWidth(Double.MAX_VALUE);

        GridPane grid = new GridPane();
        grid.setHgap(16); grid.setVgap(14);
        grid.getColumnConstraints().addAll(col50(), col50());

        DatePicker dp = new DatePicker(LocalDate.now().plusDays(1));
        dp.setStyle(Theme.field()); dp.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> hD = combo("08:00","09:00","09:30","10:00","11:00","13:30","14:00","15:30","17:00");
        ComboBox<String> dur = combo("1h","1h30","2h","3h","4h");
        ComboBox<String> type = combo("Cours magistral","Travaux Dirigés","Travaux Pratiques","Examen","Réunion","Conférence");

        // Enseignants chargés depuis la BD
        ComboBox<String> prof = new ComboBox<>();
        prof.setStyle(Theme.field()); prof.setMaxWidth(Double.MAX_VALUE);
        prof.setPromptText("Chargement…");
        new Thread(() -> {
            List<String> profs = new ArrayList<>();
            try (Connection cn = DatabaseConnection.getConnection();
                 ResultSet rs = cn.createStatement().executeQuery(
                     "SELECT CONCAT(prenom,' ',nom) AS nom FROM utilisateurs WHERE role='ENSEIGNANT' AND actif=1 ORDER BY nom")) {
                while (rs.next()) profs.add(rs.getString("nom"));
            } catch (Exception e) { System.err.println("[ReservationPage] profs: " + e.getMessage()); }
            Platform.runLater(() -> {
                prof.getItems().setAll(profs);
                if (!profs.isEmpty()) prof.setValue(profs.get(0));
            });
        }).start();

        // Groupes chargés depuis la BD
        ComboBox<String> groupe = new ComboBox<>();
        groupe.setStyle(Theme.field()); groupe.setMaxWidth(Double.MAX_VALUE);
        groupe.setPromptText("Chargement…");
        new Thread(() -> {
            List<String> groupes = new ArrayList<>();
            groupes.add("—");
            try (Connection cn = DatabaseConnection.getConnection();
                 ResultSet rs = cn.createStatement().executeQuery(
                     "SELECT nom FROM groupes ORDER BY nom")) {
                while (rs.next()) groupes.add(rs.getString("nom"));
            } catch (Exception e) { System.err.println("[ReservationPage] groupes: " + e.getMessage()); }
            Platform.runLater(() -> {
                groupe.getItems().setAll(groupes);
                groupe.setValue("—");
            });
        }).start();

        grid.add(fieldGroup("📅 Date", dp), 0, 0);
        grid.add(fieldGroup("🕐 Heure début", hD), 1, 0);
        grid.add(fieldGroup("⏱️ Durée", dur), 0, 1);
        grid.add(fieldGroup("📚 Type d'événement", type), 1, 1);
        grid.add(fieldGroup("👨‍🏫 Enseignant", prof), 0, 2);
        grid.add(fieldGroup("👥 Groupe / Classe", groupe), 1, 2);

        TextField motif = new TextField();
        motif.setPromptText("Motif de la réservation"); Theme.applyFieldFocus(motif);

        TextArea notes = new TextArea();
        notes.setPromptText("Informations supplémentaires (optionnel)...");
        notes.setStyle(Theme.field() + " -fx-pref-height:80;"); notes.setPrefRowCount(3);

        Label errLabel = new Label("");
        errLabel.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.RED + "; -fx-font-weight:600;");

        Button submit = new Button("✅  Confirmer la réservation");
        submit.setStyle(Theme.btnPrimary() + " -fx-font-size:13px; -fx-padding:12 24;");
        Theme.applyHover(submit, Theme.btnPrimary(), Theme.btnPrimaryHover());

        Button cancel = new Button("Annuler");
        cancel.setStyle(Theme.btnGhost());
        Theme.applyHover(cancel, Theme.btnGhost(), Theme.btnGhostHover());

        submit.setOnAction(e -> {
            if (motif.getText().trim().isEmpty()) {
                errLabel.setText("⚠️ Le motif est obligatoire"); return;
            }
            if (dp.getValue() == null) {
                errLabel.setText("⚠️ Sélectionnez une date"); return;
            }
            ReservationResult result = saveReservation(salleCombo.getValue(), dp.getValue(),
                hD.getValue(), dur.getValue(), motif.getText(), type.getValue());
            if (result.success) {
                errLabel.setText("");
                showSuccess(form, result.reservationId);
            } else {
                errLabel.setText("❌ " + result.message);
            }
        });

        HBox btnRow = new HBox(12, submit, cancel);
        btnRow.setAlignment(Pos.CENTER_LEFT);

        form.getChildren().addAll(fieldGroup("🏛️ Salle", salleCombo), grid,
            fieldGroup("📝 Motif", motif), fieldGroup("💬 Notes", notes), errLabel, btnRow);
        formCard.getChildren().addAll(fh, form);

        root.getChildren().addAll(title, sub, formCard);
        return root;
    }

    // [BUGFIX] Classe pour encapsuler le résultat de la sauvegarde
    private static class ReservationResult {
        boolean success;
        String message;
        int reservationId;
        
        ReservationResult(boolean success, String message, int id) {
            this.success = success;
            this.message = message;
            this.reservationId = id;
        }
    }

    // [BUGFIX] Méthode unique sans duplication
    private ReservationResult saveReservation(String salle, LocalDate date, String heure, String duree, String motif, String type) {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null || date == null || salle == null || heure == null) 
            return new ReservationResult(false, "Données manquantes", -1);

        // Convertir la durée en minutes
        int dureeMinutes = switch (duree) {
            case "1h"   -> 60;
            case "1h30" -> 90;
            case "2h"   -> 120;
            case "3h"   -> 180;
            case "4h"   -> 240;
            default     -> 60;
        };

        // Calculer heure_fin avec gestion d'erreur
        java.time.LocalTime heureDebut;
        java.time.LocalTime heureFin;
        try {
            heureDebut = java.time.LocalTime.parse(heure);
            heureFin = heureDebut.plusMinutes(dureeMinutes);
        } catch (Exception e) {
            return new ReservationResult(false, "Format d'heure invalide", -1);
        }

        // Retrouver l'id de la salle depuis son numéro (ex: "TD-01 (40 pl.)" → "TD-01")
        String salleNumero = salle.contains(" (") ? salle.substring(0, salle.indexOf(" (")) : salle;

        try (Connection c = DatabaseConnection.getConnection()) {
            // Récupérer l'id de la salle
            int salleId = -1;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id FROM salles WHERE numero = ? LIMIT 1")) {
                ps.setString(1, salleNumero);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) salleId = rs.getInt(1);
                }
            }
            if (salleId == -1) 
                return new ReservationResult(false, "Salle introuvable : " + salleNumero, -1);

            // Vérifier conflit : même salle, même date, chevauchement d'horaire
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM reservations_ponctuelles " +
                    "WHERE salle_id=? AND date_reservation=? AND statut != 'REFUSEE' " +
                    "AND heure_debut < ? AND ADDTIME(heure_debut, SEC_TO_TIME(duree*60)) > ?")) {
                ps.setInt(1, salleId);
                ps.setDate(2, java.sql.Date.valueOf(date));
                ps.setTime(3, java.sql.Time.valueOf(heureFin));
                ps.setTime(4, java.sql.Time.valueOf(heureDebut));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) 
                        return new ReservationResult(false, "Conflit : cette salle est déjà réservée sur ce créneau.", -1);
                }
            }

            // Insérer la réservation avec statut EN_ATTENTE
            // (sauf Gestionnaire/Admin qui obtiennent VALIDEE directement)
            String statut = (user.isGestionnaire() || user.isAdmin()) ? "VALIDEE" : "EN_ATTENTE";
            int reservationId = -1;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO reservations_ponctuelles " +
                    "(utilisateur_id, salle_id, date_reservation, heure_debut, heure_fin, " +
                    " duree, motif, type_evenement, statut) " +
                    "VALUES (?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1,    user.getId());
                ps.setInt(2,    salleId);
                ps.setDate(3,   java.sql.Date.valueOf(date));
                ps.setTime(4,   java.sql.Time.valueOf(heureDebut));
                ps.setTime(5,   java.sql.Time.valueOf(heureFin));
                ps.setInt(6,    dureeMinutes);
                ps.setString(7, motif);
                ps.setString(8, type);
                ps.setString(9, statut);
                ps.executeUpdate();
                
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) reservationId = rs.getInt(1);
                }
            }

            // Log de l'activité
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO logs_activite(utilisateur_id, action, description) VALUES(?,?,?)")) {
                ps.setInt(1, user.getId());
                ps.setString(2, "RESERVATION");
                ps.setString(3, "Réservation " + statut + " — " + salleNumero + " le " + date + " à " + heure);
                ps.executeUpdate();
            }

            return new ReservationResult(true, "Réservation créée avec succès", reservationId);

        } catch (Exception e) {
            System.err.println("[Réservation] Erreur sauvegarde : " + e.getMessage());
            return new ReservationResult(false, "Erreur lors de l'enregistrement", -1);
        }
    }

    private void showSuccess(VBox formContainer, int reservationId) {
        VBox msg = new VBox(8);
        msg.setAlignment(Pos.CENTER);
        msg.setStyle("-fx-background-color:rgba(0,200,150,0.1); -fx-background-radius:14; " +
            "-fx-border-color:rgba(0,200,150,0.3); -fx-border-radius:14; -fx-border-width:1; -fx-padding:20;");
        msg.setMaxWidth(500);
        Label ic = new Label("✅"); ic.setStyle("-fx-font-size:32px;");
        Label ok = new Label("Réservation créée avec succès !");
        ok.setStyle("-fx-font-size:16px; -fx-font-weight:800; -fx-text-fill:" + Theme.GREEN + ";");
        Label detail = new Label("Référence : #" + reservationId + "\nVotre réservation est en attente de validation par le gestionnaire.");
        detail.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + ";");
        msg.getChildren().addAll(ic, ok, detail);
        if (formContainer.getChildren().size() > 7) formContainer.getChildren().remove(7);
        formContainer.getChildren().add(msg);
    }

    private VBox fieldGroup(String lbl, javafx.scene.Node ctrl) {
        VBox g = new VBox(5);
        Label l = new Label(lbl); l.setStyle(Theme.label());
        g.getChildren().addAll(l, ctrl);
        return g;
    }

    private ComboBox<String> combo(String... items) {
        ComboBox<String> c = new ComboBox<>();
        c.getItems().addAll(items); c.setValue(items[0]);
        c.setStyle(Theme.field()); c.setMaxWidth(Double.MAX_VALUE);
        return c;
    }

    private ColumnConstraints col50() {
        ColumnConstraints cc = new ColumnConstraints();
        cc.setPercentWidth(50); cc.setFillWidth(true); return cc;
    }
}
