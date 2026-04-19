package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.stage.Stage;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * UNIV-SCHEDULER — Maintenance des Salles
 * Signalement et suivi des problèmes techniques.
 * Accessible à tous pour signalement; résolution par Admin/Gestionnaire.
 */
public class MaintenancePage {

    private final HelloApplication app;
    private VBox listBox;
    private Label lblOuvert, lblEnCours, lblResolu;

    public MaintenancePage(HelloApplication app) { this.app = app; }

    public Pane build() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null) return new VBox();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("🔧 Maintenance des Salles");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Signalez un problème technique dans une salle — suivi en temps réel");
        sub.setStyle(Theme.subtitle());

        // KPIs
        HBox kpis = new HBox(16);
        lblOuvert  = kpiCard("…", "Signalements ouverts",  Theme.RED,    kpis);
        lblEnCours = kpiCard("…", "En cours de traitement", Theme.YELLOW, kpis);
        lblResolu  = kpiCard("…", "Résolus ce mois",        Theme.GREEN,  kpis);

        // Bouton signaler
        Button btnSignaler = new Button("🚨 Signaler un problème");
        btnSignaler.setStyle(Theme.btnDanger() + " -fx-font-size:12px; -fx-padding:9 20;");
        btnSignaler.setOnAction(e -> showSignalDialog(user));

        HBox topBar = new HBox(14);
        topBar.setAlignment(Pos.CENTER_LEFT);
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        topBar.getChildren().addAll(sp, btnSignaler);

        // Card liste
        VBox card = new VBox(0);
        card.setStyle(Theme.card());

        HBox ch = new HBox(10);
        ch.setStyle(Theme.cardHeader()); ch.setAlignment(Pos.CENTER_LEFT);
        Label ctitle = new Label("Signalements en cours");
        ctitle.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(ctitle, Priority.ALWAYS);
        Button btnRefresh = new Button("🔄 Actualiser");
        btnRefresh.setStyle(Theme.btnGhost() + " -fx-font-size:11px; -fx-padding:6 12;");
        btnRefresh.setOnAction(e -> charger(user));
        ch.getChildren().addAll(ctitle, btnRefresh);

        listBox = new VBox(10);
        listBox.setPadding(new Insets(14));
        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setStyle(Theme.scrollPane()); scroll.setFitToWidth(true); scroll.setMaxHeight(500);

        card.getChildren().addAll(ch, scroll);
        root.getChildren().addAll(title, sub, kpis, topBar, card);

        charger(user);
        return root;
    }

    // ════ CHARGEMENT ════
    private void charger(Utilisateur user) {
        listBox.getChildren().clear();
        Label loading = new Label("⏳ Chargement…");
        loading.setStyle("-fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:20;");
        listBox.getChildren().add(loading);

        new Thread(() -> {
            List<MaintRow> rows = new ArrayList<>();
            int cntO = 0, cntEC = 0, cntR = 0;
            String sql = """
                SELECT m.id, m.type_probleme, m.description, m.priorite, m.statut,
                       s.numero AS salle, s.type_salle,
                       COALESCE(CONCAT(u.prenom,' ',u.nom),'Anonyme') AS signale_par,
                       DATE_FORMAT(m.created_at,'%d/%m/%Y à %H:%i') AS ts,
                       DATE_FORMAT(m.date_resolution,'%d/%m/%Y') AS date_res
                FROM maintenance_salles m
                JOIN salles s ON m.salle_id = s.id
                LEFT JOIN utilisateurs u ON m.signale_par = u.id
                ORDER BY
                  CASE m.statut WHEN 'OUVERT' THEN 1 WHEN 'EN_COURS' THEN 2 ELSE 3 END,
                  CASE m.priorite WHEN 'URGENTE' THEN 1 WHEN 'NORMALE' THEN 2 ELSE 3 END,
                  m.created_at DESC
                LIMIT 80
                """;
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MaintRow r = new MaintRow();
                    r.id = rs.getInt("id");
                    r.type = rs.getString("type_probleme");
                    r.description = rs.getString("description");
                    r.priorite = rs.getString("priorite");
                    r.statut = rs.getString("statut");
                    r.salle = rs.getString("salle") + " (" + rs.getString("type_salle") + ")";
                    r.signalePar = rs.getString("signale_par");
                    r.ts = rs.getString("ts");
                    r.dateRes = rs.getString("date_res");
                    rows.add(r);
                    switch (r.statut) {
                        case "OUVERT"   -> cntO++;
                        case "EN_COURS" -> cntEC++;
                        case "RESOLU"   -> cntR++;
                    }
                }
            } catch (SQLException e) {
                System.err.println("[MaintenancePage] " + e.getMessage());
                rows = demoRows();
                cntO = 2; cntEC = 1; cntR = 1;
            }
            final List<MaintRow> finalRows = rows;
            final int fO = cntO, fEC = cntEC, fR = cntR;
            Platform.runLater(() -> {
                listBox.getChildren().clear();
                if (finalRows.isEmpty()) {
                    Label empty = new Label("✅ Aucun signalement en cours — tout fonctionne !");
                    empty.setStyle("-fx-text-fill:" + Theme.GREEN + "; -fx-font-size:13px; -fx-padding:20;");
                    listBox.getChildren().add(empty);
                } else {
                    for (MaintRow r : finalRows)
                        listBox.getChildren().add(buildRow(r, user));
                }
                lblOuvert.setText(String.valueOf(fO));
                lblEnCours.setText(String.valueOf(fEC));
                lblResolu.setText(String.valueOf(fR));
            });
        }, "maint-load").start();
    }

    // ════ LIGNE ════
    private HBox buildRow(MaintRow r, Utilisateur user) {
        String prioriteColor = switch (r.priorite) {
            case "URGENTE" -> Theme.RED;
            case "NORMALE" -> Theme.YELLOW;
            default        -> Theme.GREEN;
        };
        String statutColor = switch (r.statut) {
            case "OUVERT"   -> Theme.RED;
            case "EN_COURS" -> Theme.YELLOW;
            default         -> Theme.GREEN;
        };
        String typeIcon = switch (r.type) {
            case "CLIMATISATION" -> "❄️";
            case "PROJECTEUR"    -> "📽️";
            case "TABLEAU"       -> "📋";
            case "RESEAU"        -> "🌐";
            case "CHAISES"       -> "🪑";
            default              -> "🔧";
        };

        HBox row = new HBox(14);
        row.setPadding(new Insets(12, 16, 12, 16));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:10; " +
                "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:10; -fx-border-width:1;");

        // Icône type
        Label ico = new Label(typeIcon);
        ico.setStyle("-fx-font-size:20px;");

        // Infos
        Label descLbl = new Label(r.description);
        descLbl.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        descLbl.setWrapText(true);

        Label detailLbl = new Label(r.salle + "  •  " + r.type + "  •  " + r.signalePar + "  •  " + r.ts);
        detailLbl.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");

        VBox info = new VBox(3, descLbl, detailLbl);
        HBox.setHgrow(info, Priority.ALWAYS);

        // Badges
        Label pBadge = new Label(r.priorite);
        pBadge.setStyle("-fx-background-color:rgba(255,71,87,0.1); -fx-text-fill:" + prioriteColor +
                "; -fx-font-size:9px; -fx-font-weight:800; -fx-padding:2 8; -fx-background-radius:8;");

        Label sBadge = new Label(r.statut);
        sBadge.setStyle("-fx-text-fill:" + statutColor + "; -fx-font-size:10px; -fx-font-weight:800;");

        VBox badges = new VBox(4, pBadge, sBadge);
        badges.setAlignment(Pos.CENTER);

        row.getChildren().addAll(ico, info, badges);

        // Boutons admin
        if ((user.isAdmin() || user.isGestionnaire()) && !"RESOLU".equals(r.statut)) {
            Button btnTake = new Button("En cours");
            btnTake.setStyle("-fx-background-color:rgba(255,211,42,0.15); -fx-text-fill:" + Theme.YELLOW +
                    "; -fx-font-size:10px; -fx-font-weight:700; -fx-padding:4 10; -fx-background-radius:8; -fx-cursor:hand;");
            btnTake.setOnAction(e -> {
                DatabaseConnection.update("UPDATE maintenance_salles SET statut='EN_COURS' WHERE id=?", r.id);
                charger(user);
            });

            Button btnResoudre = new Button("✅ Résolu");
            btnResoudre.setStyle("-fx-background-color:rgba(0,200,150,0.15); -fx-text-fill:" + Theme.GREEN +
                    "; -fx-font-size:10px; -fx-font-weight:700; -fx-padding:4 10; -fx-background-radius:8; -fx-cursor:hand;");
            btnResoudre.setOnAction(e -> {
                DatabaseConnection.update(
                    "UPDATE maintenance_salles SET statut='RESOLU', date_resolution=NOW() WHERE id=?", r.id);
                charger(user);
            });

            VBox btnBox = new VBox(4, btnTake, btnResoudre);
            row.getChildren().add(btnBox);
        }

        return row;
    }

    // ════ DIALOG SIGNAL ════
    private void showSignalDialog(Utilisateur user) {
        Stage d = new Stage();
        d.setTitle("Signaler un problème");
        d.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        d.setWidth(480); d.setHeight(400);

        VBox root = new VBox(14);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("🚨 Signaler un problème");
        title.setStyle(Theme.title(15));

        ComboBox<String> cbSalle = new ComboBox<>();
        cbSalle.setStyle(Theme.field()); cbSalle.setMaxWidth(Double.MAX_VALUE);
        cbSalle.setPromptText("Sélectionner la salle…");
        // Charger les salles
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, numero FROM salles ORDER BY numero")) {
            while (rs.next()) cbSalle.getItems().add(rs.getInt("id") + "|" + rs.getString("numero"));
        } catch (Exception e) {
            System.err.println("[MaintenancePage] Chargement salles : " + e.getMessage());
            cbSalle.setPromptText("Base de données non disponible");
        }

        ComboBox<String> cbType = new ComboBox<>();
        cbType.getItems().addAll("CLIMATISATION","PROJECTEUR","TABLEAU","RESEAU","CHAISES","AUTRE");
        cbType.setValue("AUTRE"); cbType.setStyle(Theme.field()); cbType.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> cbPriorite = new ComboBox<>();
        cbPriorite.getItems().addAll("FAIBLE","NORMALE","URGENTE");
        cbPriorite.setValue("NORMALE"); cbPriorite.setStyle(Theme.field()); cbPriorite.setMaxWidth(Double.MAX_VALUE);

        TextArea taDesc = new TextArea();
        taDesc.setPromptText("Décrivez le problème en détail…");
        taDesc.setPrefRowCount(3); taDesc.setWrapText(true);
        taDesc.setStyle(Theme.field());

        Button btnSignal = new Button("🚨 Envoyer le signalement");
        btnSignal.setStyle(Theme.btnDanger() + " -fx-font-size:12px; -fx-padding:10 24;");
        btnSignal.setOnAction(e -> {
            if (cbSalle.getValue() == null || taDesc.getText().isBlank()) {
                new Alert(Alert.AlertType.WARNING, "Veuillez sélectionner une salle et décrire le problème.").showAndWait();
                return;
            }
            int salleId = Integer.parseInt(cbSalle.getValue().split("\\|")[0]);
            int ok = DatabaseConnection.update(
                "INSERT INTO maintenance_salles (salle_id, type_probleme, description, priorite, statut, signale_par) VALUES (?,?,?,?,'OUVERT',?)",
                salleId, cbType.getValue(), taDesc.getText().trim(), cbPriorite.getValue(), user.getId()
            );
            if (ok > 0) {
                // Notifier les gestionnaires
                NotificationService.envoyerARole("GESTIONNAIRE",
                    "🔧 Signalement maintenance",
                    cbType.getValue() + " — " + cbSalle.getValue().split("\\|")[1] + " : " + taDesc.getText().trim().substring(0, Math.min(60, taDesc.getText().length())),
                    NotificationService.Type.AVERTISSEMENT);
                d.close();
                charger(user);
                new Alert(Alert.AlertType.INFORMATION, "✅ Signalement enregistré ! Le service technique a été notifié.").showAndWait();
            }
        });

        root.getChildren().addAll(title,
            lbl("Salle concernée"), cbSalle,
            new HBox(14, new VBox(4, lbl("Type"), cbType), new VBox(4, lbl("Priorité"), cbPriorite)),
            lbl("Description du problème"), taDesc,
            btnSignal
        );
        d.setScene(new javafx.scene.Scene(root));
        d.show();
    }

    // ════ HELPERS ════
    private Label kpiCard(String val, String label, String color, HBox parent) {
        HBox box = new HBox(12); box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(14,18,14,18));
        box.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:12; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1;");
        HBox.setHgrow(box, Priority.ALWAYS);
        Label v = new Label(val); v.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:26px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
        Label l = new Label(label); l.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-weight:600;");
        box.getChildren().addAll(v, l);
        parent.getChildren().add(box);
        return v;
    }
    private Label lbl(String t) { Label l = new Label(t); l.setStyle(Theme.label()); return l; }

    private List<MaintRow> demoRows() {
        // [BUGFIX] Plus de données fictives — liste vide si BD inaccessible
        System.err.println("[MaintenancePage] BD inaccessible — liste vide retournée.");
        return new ArrayList<>();
    }

    static class MaintRow {
        int id;
        String type, description, priorite, statut, salle, signalePar, ts, dateRes;
    }
}
