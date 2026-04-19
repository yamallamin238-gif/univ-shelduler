package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.NotificationService;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * UNIV-SCHEDULER — Page Annonces & Communications
 * Affiche les annonces de l'université selon le rôle de l'utilisateur.
 * Les admins/gestionnaires peuvent créer des annonces.
 */
public class AnnoncesPage {

    private final HelloApplication app;
    private VBox listBox;
    private Label badgeLbl;

    public AnnoncesPage(HelloApplication app) { this.app = app; }

    public Pane build() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null) return new VBox();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        // ── Header ──
        Label title = new Label("📢 Annonces & Communications");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Informations officielles de l'Université Iba Der Thiam de Thiès");
        sub.setStyle(Theme.subtitle());

        // ── Bouton créer (admin/gestionnaire) ──
        HBox headerRow = new HBox(14);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(new Region(), Priority.ALWAYS);
        Label titleBox = new Label();
        HBox.setHgrow(titleBox, Priority.ALWAYS);
        headerRow.getChildren().add(titleBox);

        if (user.isAdmin() || user.isGestionnaire()) {
            Button btnNouvelle = new Button("✏️  Nouvelle annonce");
            btnNouvelle.setStyle(Theme.btnPrimary() + " -fx-font-size:12px; -fx-padding:8 18;");
            btnNouvelle.setOnMouseEntered(e -> btnNouvelle.setStyle(Theme.btnPrimaryHover() + " -fx-font-size:12px; -fx-padding:8 18;"));
            btnNouvelle.setOnMouseExited(e -> btnNouvelle.setStyle(Theme.btnPrimary() + " -fx-font-size:12px; -fx-padding:8 18;"));
            btnNouvelle.setOnAction(e -> showCreateDialog(user));
            headerRow.getChildren().add(btnNouvelle);
        }

        // ── Card principale ──
        VBox card = new VBox(0);
        card.setStyle(Theme.card());

        HBox ch = new HBox(10);
        ch.setStyle(Theme.cardHeader());
        ch.setAlignment(Pos.CENTER_LEFT);
        Label ctitle = new Label("Annonces actives");
        ctitle.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(ctitle, Priority.ALWAYS);

        badgeLbl = new Label("…");
        badgeLbl.setStyle("-fx-background-color:rgba(61,126,255,0.15); -fx-text-fill:" + Theme.ACCENT +
                "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:12;");

        Button btnRefresh = new Button("🔄 Actualiser");
        btnRefresh.setStyle(Theme.btnGhost() + " -fx-font-size:11px; -fx-padding:6 12;");
        Theme.applyHover(btnRefresh, Theme.btnGhost(), Theme.btnGhostHover());
        btnRefresh.setOnAction(e -> charger(user));
        ch.getChildren().addAll(ctitle, badgeLbl, btnRefresh);

        listBox = new VBox(12);
        listBox.setPadding(new Insets(16));

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setStyle(Theme.scrollPane());
        scroll.setFitToWidth(true);
        scroll.setMaxHeight(520);

        card.getChildren().addAll(ch, scroll);
        root.getChildren().addAll(title, sub, headerRow, card);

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
            List<AnnonceRow> rows = new ArrayList<>();
            String sql = """
                SELECT a.id, a.titre, a.contenu, a.priorite, a.cible_role,
                       a.date_expiration, a.nb_vues,
                       CONCAT(u.prenom,' ',u.nom) AS auteur,
                       DATE_FORMAT(a.created_at,'%d/%m/%Y') AS date_creation
                FROM annonces a
                JOIN utilisateurs u ON a.auteur_id = u.id
                WHERE a.actif = 1
                  AND (a.date_expiration IS NULL OR a.date_expiration >= CURDATE())
                  AND (a.cible_role = 'TOUS' OR a.cible_role = ?)
                ORDER BY
                  CASE a.priorite WHEN 'URGENT' THEN 1 WHEN 'IMPORTANT' THEN 2 ELSE 3 END,
                  a.created_at DESC
                LIMIT 50
                """;
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, user.getRole());
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    AnnonceRow r = new AnnonceRow();
                    r.id = rs.getInt("id");
                    r.titre = rs.getString("titre");
                    r.contenu = rs.getString("contenu");
                    r.priorite = rs.getString("priorite");
                    r.cibleRole = rs.getString("cible_role");
                    r.auteur = rs.getString("auteur");
                    r.dateCreation = rs.getString("date_creation");
                    r.nbVues = rs.getInt("nb_vues");
                    rows.add(r);
                }
                // Incrémenter nb_vues
                if (!rows.isEmpty()) {
                    try (PreparedStatement ps2 = conn.prepareStatement(
                            "UPDATE annonces SET nb_vues = nb_vues + 1 WHERE cible_role = 'TOUS' OR cible_role = ?")) {
                        ps2.setString(1, user.getRole());
                        ps2.executeUpdate();
                    }
                }
            } catch (SQLException e) {
                System.err.println("[AnnoncesPage] " + e.getMessage());
                rows = demoRows();
            }

            final List<AnnonceRow> finalRows = rows;
            Platform.runLater(() -> {
                listBox.getChildren().clear();
                if (finalRows.isEmpty()) {
                    Label empty = new Label("✅ Aucune annonce pour le moment");
                    empty.setStyle("-fx-text-fill:" + Theme.TEXT3 + "; -fx-font-size:13px; -fx-padding:20;");
                    listBox.getChildren().add(empty);
                } else {
                    badgeLbl.setText(finalRows.size() + " annonce" + (finalRows.size() > 1 ? "s" : ""));
                    for (AnnonceRow r : finalRows) {
                        listBox.getChildren().add(buildAnnonceCard(r, user));
                    }
                }
            });
        }, "annonces-load").start();
    }

    // ════ CARTE ANNONCE ════
    private VBox buildAnnonceCard(AnnonceRow r, Utilisateur user) {
        String prioriteColor = switch (r.priorite) {
            case "URGENT"    -> Theme.RED;
            case "IMPORTANT" -> Theme.YELLOW;
            default          -> Theme.ACCENT;
        };
        String prioriteBg = switch (r.priorite) {
            case "URGENT"    -> "rgba(255,71,87,0.08)";
            case "IMPORTANT" -> "rgba(255,211,42,0.08)";
            default          -> "rgba(61,126,255,0.08)";
        };

        VBox card = new VBox(10);
        card.setPadding(new Insets(16, 18, 16, 18));
        card.setStyle("-fx-background-color:" + prioriteBg +
                "; -fx-background-radius:12; -fx-border-color:" + prioriteColor +
                "; -fx-border-radius:12; -fx-border-width:1;");

        // Header ligne
        Label prioriteBadge = new Label("  " + r.priorite + "  ");
        prioriteBadge.setStyle("-fx-background-color:" + prioriteColor +
                "; -fx-text-fill:white; -fx-font-size:9px; -fx-font-weight:800;" +
                " -fx-padding:2 8; -fx-background-radius:8;");

        Label cibleBadge = new Label(r.cibleRole);
        cibleBadge.setStyle("-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + Theme.ACCENT +
                "; -fx-font-size:9px; -fx-font-weight:700; -fx-padding:2 8; -fx-background-radius:8;");

        Label dateLbl = new Label("📅 " + r.dateCreation + "  |  👤 " + r.auteur);
        dateLbl.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
        HBox.setHgrow(dateLbl, Priority.ALWAYS);

        Label vuesLbl = new Label("👁 " + r.nbVues);
        vuesLbl.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");

        HBox headerRow = new HBox(8, prioriteBadge, cibleBadge, dateLbl, vuesLbl);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        // Titre
        Label titreLbl = new Label(r.titre);
        titreLbl.setStyle("-fx-font-size:14px; -fx-font-weight:800; -fx-text-fill:" + Theme.TEXT + ";");
        titreLbl.setWrapText(true);

        // Contenu
        Label contenuLbl = new Label(r.contenu);
        contenuLbl.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT2 + "; -fx-line-spacing:3;");
        contenuLbl.setWrapText(true);

        card.getChildren().addAll(headerRow, titreLbl, contenuLbl);

        // Bouton supprimer (admin)
        if (user.isAdmin()) {
            Button btnDel = new Button("🗑 Supprimer");
            btnDel.setStyle(Theme.btnDanger() + " -fx-font-size:10px; -fx-padding:4 10;");
            btnDel.setOnAction(e -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Supprimer cette annonce ?", ButtonType.YES, ButtonType.NO);
                if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                    DatabaseConnection.update("UPDATE annonces SET actif=0 WHERE id=?", r.id);
                    charger(user);
                }
            });
            HBox btnRow = new HBox(btnDel);
            btnRow.setAlignment(Pos.CENTER_RIGHT);
            card.getChildren().add(btnRow);
        }

        return card;
    }

    // ════ DIALOG CRÉATION ════
    private void showCreateDialog(Utilisateur user) {
        Stage dialog = new Stage();
        dialog.setTitle("Nouvelle annonce");
        dialog.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        dialog.setWidth(560); dialog.setHeight(480);

        VBox root = new VBox(16);
        root.setPadding(new Insets(28));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("✏️ Nouvelle annonce");
        title.setStyle(Theme.title(16));

        TextField tfTitre = new TextField();
        tfTitre.setPromptText("Titre de l'annonce");
        Theme.applyFieldFocus(tfTitre);

        TextArea taConte = new TextArea();
        taConte.setPromptText("Contenu de l'annonce…");
        taConte.setPrefRowCount(4);
        taConte.setWrapText(true);
        taConte.setStyle(Theme.field());

        ComboBox<String> cbPriorite = new ComboBox<>();
        cbPriorite.getItems().addAll("INFO", "IMPORTANT", "URGENT");
        cbPriorite.setValue("INFO");
        cbPriorite.setStyle(Theme.field()); cbPriorite.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> cbCible = new ComboBox<>();
        cbCible.getItems().addAll("TOUS","ETUDIANT","ENSEIGNANT","GESTIONNAIRE","ADMIN");
        cbCible.setValue("TOUS");
        cbCible.setStyle(Theme.field()); cbCible.setMaxWidth(Double.MAX_VALUE);

        Button btnPublier = new Button("📢 Publier");
        btnPublier.setStyle(Theme.btnPrimary() + " -fx-font-size:13px; -fx-padding:10 28;");
        btnPublier.setOnAction(e -> {
            if (tfTitre.getText().isBlank() || taConte.getText().isBlank()) {
                new Alert(Alert.AlertType.WARNING, "Titre et contenu sont obligatoires.").showAndWait();
                return;
            }
            int ok = DatabaseConnection.update(
                "INSERT INTO annonces (titre, contenu, auteur_id, cible_role, priorite, date_expiration) VALUES (?,?,?,?,?, DATE_ADD(CURDATE(), INTERVAL 30 DAY))",
                tfTitre.getText().trim(), taConte.getText().trim(),
                user.getId(), cbCible.getValue(), cbPriorite.getValue());
            if (ok > 0) {
                // Envoyer une notification push aux destinataires
                String cible  = cbCible.getValue();
                String titre  = tfTitre.getText().trim();
                String contenu = taConte.getText().trim().length() > 120
                    ? taConte.getText().trim().substring(0, 120) + "…"
                    : taConte.getText().trim();
                NotificationService.Type nType = switch (cbPriorite.getValue() != null ? cbPriorite.getValue() : "NORMALE") {
                    case "HAUTE"   -> NotificationService.Type.AVERTISSEMENT;
                    case "URGENTE" -> NotificationService.Type.ERREUR;
                    default        -> NotificationService.Type.INFO;
                };
                if ("TOUS".equals(cible)) {
                    NotificationService.envoyerATous("📢 " + titre, contenu, nType);
                } else {
                    NotificationService.envoyerARole(cible, "📢 " + titre, contenu, nType);
                }
                dialog.close();
                charger(user);
            }
        });

        Button btnAnnuler = new Button("Annuler");
        btnAnnuler.setStyle(Theme.btnGhost());
        btnAnnuler.setOnAction(e -> dialog.close());

        HBox btnRow = new HBox(12, btnPublier, btnAnnuler);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        root.getChildren().addAll(title,
            label("Titre"), tfTitre,
            label("Contenu"), taConte,
            new HBox(16, vbox("Priorité", cbPriorite), vbox("Destinataires", cbCible)),
            btnRow);
        dialog.setScene(new javafx.scene.Scene(root));
        dialog.show();
    }

    // ════ HELPERS ════
    private Label label(String text) {
        Label l = new Label(text.toUpperCase());
        l.setStyle(Theme.label());
        return l;
    }
    private VBox vbox(String lbl, javafx.scene.Node node) {
        VBox b = new VBox(4, label(lbl), node);
        HBox.setHgrow(b, Priority.ALWAYS);
        return b;
    }
    private List<AnnonceRow> demoRows() {
        // [BUGFIX] Plus de données fictives — liste vide si BD inaccessible
        System.err.println("[AnnoncesPage] BD inaccessible — aucune annonce de démo.");
        return new ArrayList<>();
    }

    static class AnnonceRow {
        int id, nbVues;
        String titre, contenu, priorite, cibleRole, auteur, dateCreation;
    }
}
