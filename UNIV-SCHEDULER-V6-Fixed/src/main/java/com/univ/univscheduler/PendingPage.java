package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.*;

/**
 * UNIV-SCHEDULER — PendingPage (réécrite)
 * Lit les vraies réservations EN_ATTENTE depuis la BD.
 * Valider / Refuser → met à jour la BD + envoie notification automatique au demandeur.
 */
public class PendingPage {
    private final HelloApplication app;
    private TableView<PRow> table;
    private Label badgeLbl, lblEn, lblVal, lblRef;

    public PendingPage(HelloApplication app) { this.app = app; }

    public Pane build() {
        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("⏳ Réservations en attente");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Validez ou refusez les demandes — les demandeurs sont notifiés automatiquement 🔔");
        sub.setStyle(Theme.subtitle());

        // KPI stats
        HBox kpis = new HBox(16);
        lblEn  = kpiCard("…", "En attente",       Theme.YELLOW, kpis);
        lblVal = kpiCard("…", "Validées ce mois",  Theme.GREEN,  kpis);
        lblRef = kpiCard("…", "Refusées ce mois",  Theme.RED,    kpis);

        // Table card
        VBox card = new VBox(0);
        card.setStyle(Theme.card());

        HBox ch = new HBox(10);
        ch.setStyle(Theme.cardHeader()); ch.setAlignment(Pos.CENTER_LEFT);
        Label ctitle = new Label("Demandes en attente de validation");
        ctitle.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(ctitle, Priority.ALWAYS);
        badgeLbl = new Label("…");
        badgeLbl.setStyle("-fx-background-color:rgba(255,211,42,0.15); -fx-text-fill:" + Theme.YELLOW +
                "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:12;");

        Button btnRefresh = new Button("🔄 Actualiser");
        btnRefresh.setStyle(Theme.btnGhost() + " -fx-font-size:11px; -fx-padding:6 12;");
        Theme.applyHover(btnRefresh, Theme.btnGhost(), Theme.btnGhostHover());
        btnRefresh.setOnAction(e -> charger());
        ch.getChildren().addAll(ctitle, badgeLbl, btnRefresh);

        table = buildTable();
        VBox tbody = new VBox(table);
        tbody.setPadding(new Insets(14));
        card.getChildren().addAll(ch, tbody);

        root.getChildren().addAll(title, sub, kpis, card);
        charger();
        return root;
    }

    // ════ CONSTRUCTION TABLE ════
    private TableView<PRow> buildTable() {
        TableView<PRow> t = new TableView<>();
        t.setStyle(Theme.table() + " -fx-pref-height:400;");
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Label empty = new Label("✅ Aucune réservation en attente");
        empty.setStyle("-fx-text-fill:" + Theme.TEXT3 + "; -fx-font-size:13px;");
        t.setPlaceholder(empty);

        t.getColumns().addAll(
                col("Demandeur", "demandeur", 145),
                col("Salle",     "salle",      95),
                col("Date",      "date",       95),
                col("Créneau",   "creneau",   105),
                col("Motif",     "motif",     175),
                col("Soumis",    "soumis",     75),
                buildActionsCol(t)
        );
        return t;
    }

    private TableColumn<PRow, Void> buildActionsCol(TableView<PRow> t) {
        TableColumn<PRow, Void> c = new TableColumn<>("Actions");
        c.setPrefWidth(185);
        c.setCellFactory(tc -> new TableCell<>() {
            final Button val = new Button("✅ Valider");
            final Button ref = new Button("✕ Refuser");
            final HBox box = new HBox(8, val, ref);
            {
                val.setStyle(Theme.btnSuccess() + " -fx-font-size:11px; -fx-padding:5 11;");
                ref.setStyle(Theme.btnDanger()  + " -fx-font-size:11px; -fx-padding:5 10;");
                box.setAlignment(Pos.CENTER_LEFT);
                val.setOnAction(e -> {
                    PRow row = getTableRow().getItem();
                    if (row != null) traiter(row, "VALIDEE");
                });
                ref.setOnAction(e -> {
                    PRow row = getTableRow().getItem();
                    if (row != null) traiter(row, "REFUSEE");
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                setGraphic(empty || getTableRow() == null || getTableRow().getItem() == null ? null : box);
            }
        });
        return c;
    }

    // ════ TRAITEMENT (BD + NOTIF) ════
    private void traiter(PRow row, String statut) {
        val_ref_buttons_disable(true);
        new Thread(() -> {
            Utilisateur gestionnaire = UserSession.getInstance().getUtilisateurConnecte();
            int gestId = (gestionnaire != null) ? gestionnaire.getId() : -1;

            boolean ok;
            if ("VALIDEE".equals(statut) && gestId > 0) {
                // Renseigner validee_par et date_validation en même temps
                ok = DatabaseConnection.update(
                    "UPDATE reservations_ponctuelles " +
                    "SET statut=?, validee_par=?, date_validation=NOW() WHERE id=?",
                    statut, gestId, row.id) > 0;
            } else {
                ok = DatabaseConnection.update(
                    "UPDATE reservations_ponctuelles SET statut=? WHERE id=?",
                    statut, row.id) > 0;
            }

            Platform.runLater(() -> {
                val_ref_buttons_disable(false);
                if (ok) {
                    // Notification automatique au demandeur
                    if ("VALIDEE".equals(statut)) {
                        NotificationService.envoyer(row.utilisateurId,
                            "✅ Réservation approuvée",
                            "Votre demande — " + row.salle() + " le " + row.date() +
                            " " + row.creneau() + " — a été approuvée par le gestionnaire.",
                            NotificationService.Type.SUCCES);
                    } else {
                        NotificationService.envoyer(row.utilisateurId,
                            "❌ Réservation refusée",
                            "Votre demande pour " + row.salle() + " le " + row.date() +
                            " a été refusée. Contactez votre gestionnaire pour plus d'informations.",
                            NotificationService.Type.ERREUR);
                    }
                    charger(); // reload complet
                } else {
                    new Alert(Alert.AlertType.ERROR,
                        "Impossible de mettre à jour la réservation en base de données.\n" +
                        "Vérifiez que la connexion MySQL est active.").showAndWait();
                }
            });
        }, "pending-traiter").start();
    }

    private void val_ref_buttons_disable(boolean b) {
        // désactive/réactive tous les boutons de la table pendant le traitement
        table.setDisable(b);
    }

    // ════ CHARGEMENT BD ════
    private void charger() {
        table.setItems(FXCollections.observableArrayList()); // clear
        new Thread(() -> {
            ObservableList<PRow> rows = FXCollections.observableArrayList();
            int cntEn = 0, cntVal = 0, cntRef = 0;

            String sqlEn = """
                SELECT r.id, r.utilisateur_id,
                       CONCAT(u.prenom,' ',u.nom) AS demandeur,
                       s.numero                    AS salle,
                       DATE_FORMAT(r.date_reservation,'%d/%m/%Y')  AS date_fmt,
                       CONCAT(TIME_FORMAT(r.heure_debut,'%H:%i'),'–',
                              TIME_FORMAT(ADDTIME(r.heure_debut,SEC_TO_TIME(r.duree*60)),'%H:%i')) AS creneau,
                       COALESCE(r.motif,'–')         AS motif,
                       DATE_FORMAT(r.created_at,'%d/%m') AS soumis
                FROM reservations_ponctuelles r
                JOIN utilisateurs u ON u.id=r.utilisateur_id
                JOIN salles       s ON s.id=r.salle_id
                WHERE r.statut='EN_ATTENTE'
                ORDER BY r.date_reservation, r.heure_debut
                LIMIT 100
                """;
            try (Connection c = DatabaseConnection.getConnection();
                 PreparedStatement ps = c.prepareStatement(sqlEn);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new PRow(rs.getInt("id"), rs.getInt("utilisateur_id"),
                        rs.getString("demandeur"), rs.getString("salle"),
                        rs.getString("date_fmt"),  rs.getString("creneau"),
                        rs.getString("motif"),     rs.getString("soumis")));
                    cntEn++;
                }
            } catch (SQLException e) {
                System.err.println("[PendingPage] Chargement : " + e.getMessage());
                rows.addAll(demoRows());
                cntEn = rows.size();
            }

            // Stats mois
            try (Connection c = DatabaseConnection.getConnection()) {
                try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM reservations_ponctuelles WHERE statut='VALIDEE' AND MONTH(date_reservation)=MONTH(NOW())"); ResultSet rs = ps.executeQuery()) { if (rs.next()) cntVal = rs.getInt(1); }
                try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM reservations_ponctuelles WHERE statut='REFUSEE'   AND MONTH(date_reservation)=MONTH(NOW())"); ResultSet rs = ps.executeQuery()) { if (rs.next()) cntRef = rs.getInt(1); }
            } catch (SQLException ignored) {}

            final int en = cntEn, val = cntVal, ref = cntRef;
            Platform.runLater(() -> {
                table.setItems(rows);
                badgeLbl.setText(en + " en attente");
                lblEn.setText(String.valueOf(en));
                lblVal.setText(String.valueOf(val));
                lblRef.setText(String.valueOf(ref));
            });
        }, "pending-load").start();
    }

    // ════ HELPERS UI ════
    private Label kpiCard(String val, String lbl, String color, HBox parent) {
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(14, 18, 14, 18));
        box.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:12; " +
                "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1;");
        HBox.setHgrow(box, Priority.ALWAYS);
        Label v = new Label(val);
        v.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:26px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
        Label l = new Label(lbl);
        l.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-weight:600;");
        box.getChildren().addAll(v, l);
        parent.getChildren().add(box);
        return v; // returns the value label for later update
    }

    private <T> TableColumn<PRow, String> col(String name, String prop, double w) {
        TableColumn<PRow, String> c = new TableColumn<>(name);
        c.setPrefWidth(w);
        c.setCellValueFactory(d -> switch (prop) {
            case "demandeur" -> d.getValue().demandeurP();
            case "salle"     -> d.getValue().salleP();
            case "date"      -> d.getValue().dateP();
            case "creneau"   -> d.getValue().creneauP();
            case "motif"     -> d.getValue().motifP();
            case "soumis"    -> d.getValue().soumisP();
            default          -> new SimpleStringProperty("");
        });
        return c;
    }

    private ObservableList<PRow> demoRows() {
        // [BUGFIX] Plus de données fictives en fallback — liste vide si BD inaccessible
        System.err.println("[PendingPage] BD inaccessible — liste vide retournée.");
        return FXCollections.observableArrayList();
    }

    // ════ DTO ════
    static class PRow {
        final int id, utilisateurId;
        private final SimpleStringProperty dem, sal, dat, cren, mot, sub;

        PRow(int id, int uid, String dem, String sal, String dat, String cren, String mot, String sub) {
            this.id            = id;
            this.utilisateurId = uid;
            this.dem  = new SimpleStringProperty(dem);
            this.sal  = new SimpleStringProperty(sal);
            this.dat  = new SimpleStringProperty(dat);
            this.cren = new SimpleStringProperty(cren);
            this.mot  = new SimpleStringProperty(mot);
            this.sub  = new SimpleStringProperty(sub);
        }

        String salle()   { return sal.get(); }
        String date()    { return dat.get(); }
        String creneau() { return cren.get(); }

        SimpleStringProperty demandeurP() { return dem; }
        SimpleStringProperty salleP()     { return sal; }
        SimpleStringProperty dateP()      { return dat; }
        SimpleStringProperty creneauP()   { return cren; }
        SimpleStringProperty motifP()     { return mot; }
        SimpleStringProperty soumisP()    { return sub; }
    }
}
