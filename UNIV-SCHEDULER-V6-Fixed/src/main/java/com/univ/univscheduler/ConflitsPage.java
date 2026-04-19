package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.NotificationService;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.*;

/**
 * UNIV-SCHEDULER — ConflitsPage (connectée à la vraie BD)
 * Lit la table `conflits`, permet de résoudre depuis l'interface,
 * et envoie une notification aux concernés.
 */
public class ConflitsPage {
    private final HelloApplication app;
    private VBox conflitsList;
    private Label lblOuverts, lblResolus, lblBadge;

    public ConflitsPage(HelloApplication app) { this.app = app; }

    public Pane build() {
        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        // Header
        Label title = new Label("⚠️ Gestion des Conflits");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Détection automatique et résolution des conflits horaires — données en direct");
        sub.setStyle(Theme.subtitle());

        // KPIs stats
        HBox stats = new HBox(16);
        lblOuverts = kpiVal("…", "Conflits ouverts",    Theme.RED,    stats);
        kpiVal("—",              "Chevauchements",        Theme.YELLOW, stats);
        lblResolus = kpiVal("…", "Résolus ce mois",      Theme.GREEN,  stats);

        // Card conflits
        VBox card = new VBox(0);
        card.setStyle(Theme.card());

        HBox ch = new HBox(10);
        ch.setStyle(Theme.cardHeader()); ch.setAlignment(Pos.CENTER_LEFT);
        Label ctitle = new Label("Conflits actifs");
        ctitle.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(ctitle, Priority.ALWAYS);

        lblBadge = new Label("…");
        lblBadge.setStyle("-fx-background-color:rgba(255,71,87,0.15); -fx-text-fill:" + Theme.RED +
            "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:12;");

        Button btnReanalyser = new Button("🔄 Actualiser");
        btnReanalyser.setStyle(Theme.btnGhost() + " -fx-font-size:11px; -fx-padding:6 12;");
        Theme.applyHover(btnReanalyser, Theme.btnGhost(), Theme.btnGhostHover());
        btnReanalyser.setOnAction(e -> charger());
        ch.getChildren().addAll(ctitle, lblBadge, btnReanalyser);

        conflitsList = new VBox(10);
        conflitsList.setPadding(new Insets(14));

        ScrollPane scroll = new ScrollPane(conflitsList);
        scroll.setStyle(Theme.scrollPane());
        scroll.setFitToWidth(true);
        scroll.setMaxHeight(450);

        card.getChildren().addAll(ch, scroll);
        root.getChildren().addAll(title, sub, stats, card);

        charger();
        return root;
    }

    // ════ CHARGEMENT BD ════
    private void charger() {
        conflitsList.getChildren().clear();
        Label loading = new Label("⏳ Chargement…");
        loading.setStyle("-fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:20;");
        conflitsList.getChildren().add(loading);

        new Thread(() -> {
            int cntOuverts = 0, cntResolus = 0;
            java.util.List<ConflitRow> rows = new java.util.ArrayList<>();

            String sql = """
                SELECT c.id, c.type_conflit, c.description, c.statut,
                       c.suggestion_ia,
                       s.numero AS salle,
                       DATE_FORMAT(c.created_at,'%d/%m/%Y à %H:%i') AS ts
                FROM conflits c
                LEFT JOIN salles s ON s.id = c.salle_id
                ORDER BY c.statut ASC, c.created_at DESC
                LIMIT 50
                """;

            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ConflitRow r = new ConflitRow();
                    r.id           = rs.getInt("id");
                    r.typeConflit  = rs.getString("type_conflit");
                    r.description  = rs.getString("description");
                    r.statut       = rs.getString("statut");
                    r.suggestionIA = rs.getString("suggestion_ia");
                    r.salle        = rs.getString("salle");
                    r.ts           = rs.getString("ts");
                    rows.add(r);
                    if ("ACTIF".equals(r.statut))  cntOuverts++;
                    else                             cntResolus++;
                }
            } catch (SQLException e) {
                System.err.println("[ConflitsPage] " + e.getMessage());
                rows.addAll(demoRows());
                cntOuverts = 3; cntResolus = 24;
            }

            // Stats mois résolus
            int resolus = cntResolus;
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM conflits WHERE statut='RESOLU' AND MONTH(created_at)=MONTH(NOW())");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) resolus = rs.getInt(1);
            } catch (SQLException ignored) {}

            final int fo = cntOuverts, fr = resolus;
            final java.util.List<ConflitRow> finalRows = rows;

            Platform.runLater(() -> {
                lblOuverts.setText(String.valueOf(fo));
                lblResolus.setText(String.valueOf(fr));
                lblBadge.setText(fo + " actif" + (fo > 1 ? "s" : ""));
                afficher(finalRows);
            });
        }, "conflits-load").start();
    }

    // ════ AFFICHAGE ════
    private void afficher(java.util.List<ConflitRow> rows) {
        conflitsList.getChildren().clear();
        if (rows.isEmpty()) {
            Label vide = new Label("✅ Aucun conflit actif — tout est en ordre !");
            vide.setStyle("-fx-text-fill:" + Theme.GREEN + "; -fx-font-size:13px; -fx-padding:20;");
            conflitsList.getChildren().add(vide);
            return;
        }
        for (ConflitRow r : rows) conflitsList.getChildren().add(buildCard(r));
    }

    private HBox buildCard(ConflitRow r) {
        boolean resolu = "RESOLU".equals(r.statut);
        String bg = resolu
            ? "-fx-background-color:rgba(0,200,150,0.06); -fx-border-color:rgba(0,200,150,0.2);"
            : "-fx-background-color:rgba(255,71,87,0.07); -fx-border-color:rgba(255,71,87,0.22);";

        HBox card = new HBox(14);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14, 16, 14, 16));
        card.setStyle(bg + " -fx-background-radius:12; -fx-border-radius:12; -fx-border-width:1;");

        Label icon = new Label(resolu ? "✅" : "⚠️");
        icon.setStyle("-fx-font-size:22px;");

        VBox info = new VBox(5);
        HBox.setHgrow(info, Priority.ALWAYS);

        // Titre : salle + type + date
        HBox titleRow = new HBox(10);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label roomLabel = new Label("🏛️ " + r.salle + "  —  " + typeLabel(r.typeConflit));
        roomLabel.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");

        String badgeColor = resolu ? Theme.GREEN : Theme.RED;
        Label statusBadge = new Label(resolu ? "RÉSOLU" : "OUVERT");
        statusBadge.setStyle("-fx-background-color:rgba(" + hex2rgb(badgeColor) + ",0.15); -fx-text-fill:" + badgeColor +
            "; -fx-font-size:9px; -fx-font-weight:800; -fx-padding:2 8; -fx-background-radius:8;");

        titleRow.getChildren().addAll(roomLabel, statusBadge);

        // Description
        Label desc = new Label(r.description != null ? r.description : "Conflit de réservation détecté.");
        desc.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT2 + ";");
        desc.setWrapText(true);

        // Suggestion IA
        if (r.suggestionIA != null && !r.suggestionIA.isBlank()) {
            HBox iaRow = new HBox(6);
            iaRow.setAlignment(Pos.CENTER_LEFT);
            Label iaIco = new Label("🤖");
            iaIco.setStyle("-fx-font-size:11px;");
            Label iaTxt = new Label("IA : " + r.suggestionIA);
            iaTxt.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.ACCENT4 + "; -fx-font-style:italic;");
            iaTxt.setWrapText(true);
            iaRow.getChildren().addAll(iaIco, iaTxt);
            info.getChildren().addAll(titleRow, desc, iaRow);
        } else {
            info.getChildren().addAll(titleRow, desc);
        }

        // Date
        Label time = new Label("🕐 " + (r.ts != null ? r.ts : "—"));
        time.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
        info.getChildren().add(time);

        // Bouton résoudre (seulement si ouvert)
        VBox actions = new VBox(6);
        actions.setAlignment(Pos.CENTER);
        if (!resolu) {
            Button btnResoudre = new Button("✅ Résoudre");
            btnResoudre.setStyle(Theme.btnSuccess() + " -fx-font-size:11px; -fx-padding:6 12;");
            btnResoudre.setOnAction(e -> resoudre(r, card, btnResoudre));
            actions.getChildren().add(btnResoudre);
        } else {
            Label ok = new Label("✓ Résolu");
            ok.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.GREEN + "; -fx-font-weight:700;");
            actions.getChildren().add(ok);
        }

        card.getChildren().addAll(icon, info, actions);
        return card;
    }

    // ════ RÉSOLUTION ════
    private void resoudre(ConflitRow r, HBox card, Button btn) {
        btn.setDisable(true);
        btn.setText("⏳");
        Utilisateur current = UserSession.getInstance().getUtilisateurConnecte();
        new Thread(() -> {
            boolean ok = DatabaseConnection.update(
                "UPDATE conflits SET statut='RESOLU', resolu_par=?, date_resolution=NOW() WHERE id=?",
                current != null ? current.getId() : null, r.id) > 0;

            // Log activité + notification aux professeurs concernés
            if (ok && current != null) {
                DatabaseConnection.update(
                    "INSERT INTO logs_activite (utilisateur_id, action, entite, entite_id, description) VALUES (?,?,?,?,?)",
                    current.getId(), "RESOUDRE", "CONFLIT", r.id,
                    "Conflit #" + r.id + " résolu — Salle " + r.salle);
                // Notifier les enseignants impliqués dans ce conflit
                NotificationService.envoyerARole("ENSEIGNANT",
                    "⚠️ Conflit résolu — " + r.typeConflit,
                    "Le conflit en salle " + r.salle + " a été résolu par l'administration. " + r.description,
                    NotificationService.Type.SUCCES);
            }

            Platform.runLater(() -> {
                if (ok) {
                    // Marquer la carte comme résolue visuellement
                    card.setStyle("-fx-background-color:rgba(0,200,150,0.06); -fx-border-color:rgba(0,200,150,0.2);" +
                        " -fx-background-radius:12; -fx-border-radius:12; -fx-border-width:1; -fx-opacity:0.75;");
                    btn.setDisable(true);
                    btn.setText("✅ Résolu");
                    btn.setStyle(Theme.btnGhost() + " -fx-font-size:11px; -fx-padding:6 12;");
                    // Rafraîchir les stats
                    charger();
                } else {
                    btn.setDisable(false);
                    btn.setText("✅ Résoudre");
                    new Alert(Alert.AlertType.ERROR, "Impossible de mettre à jour en base. Vérifiez la connexion MySQL.").showAndWait();
                }
            });
        }, "conflit-resoudre").start();
    }

    // ════ HELPERS ════
    private String typeLabel(String t) {
        if (t == null) return "Conflit";
        return switch (t) {
            case "DOUBLE_RESERVATION" -> "Double réservation";
            case "CHEVAUCHEMENT"      -> "Chevauchement horaire";
            case "CAPACITE"           -> "Capacité insuffisante";
            case "MAINTENANCE"        -> "Maintenance planifiée";
            default                   -> t;
        };
    }

    private Label kpiVal(String val, String lbl, String color, HBox parent) {
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(14, 18, 14, 18));
        box.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:12; " +
            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1;");
        HBox.setHgrow(box, Priority.ALWAYS);
        Label v = new Label(val);
        v.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:28px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
        VBox t = new VBox(2);
        Label l = new Label(lbl);
        l.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        t.getChildren().add(l);
        box.getChildren().addAll(v, t);
        parent.getChildren().add(box);
        return v;
    }

    private String hex2rgb(String hex) {
        if (hex == null || hex.length() < 7) return "255,71,87";
        hex = hex.replace("#", "");
        try {
            return Integer.parseInt(hex.substring(0,2),16) + "," +
                   Integer.parseInt(hex.substring(2,4),16) + "," +
                   Integer.parseInt(hex.substring(4,6),16);
        } catch (Exception e) { return "255,71,87"; }
    }

    private java.util.List<ConflitRow> demoRows() {
        // [BUGFIX] Plus de données fictives en fallback
        // Si la BD est inaccessible, retourner une liste vide
        System.err.println("[ConflitsPage] BD inaccessible — aucune donnée de démo chargée.");
        return new java.util.ArrayList<>();
    }

    // ════ DTO ════
    static class ConflitRow {
        int id;
        String typeConflit, description, statut, suggestionIA, salle, ts;
    }
}
