package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.sql.*;

public class UsersPage {
    private final HelloApplication app;
    public UsersPage(HelloApplication app) { this.app = app; }

    public Pane build() {
        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        VBox hl = new VBox(3);
        Label h1 = new Label("👥 Gestion des Utilisateurs"); h1.setStyle(Theme.title(20));
        Label h2 = new Label("Administrateurs, Gestionnaires, Enseignants, Étudiants"); h2.setStyle(Theme.subtitle());
        hl.getChildren().addAll(h1, h2);
        HBox.setHgrow(hl, Priority.ALWAYS);
        Button btnAdd = new Button("+ Nouvel utilisateur");
        btnAdd.setStyle(Theme.btnPrimary());
        Theme.applyHover(btnAdd, Theme.btnPrimary(), Theme.btnPrimaryHover());
        btnAdd.setOnAction(e -> new AdminUsersPage().show());
        header.getChildren().addAll(hl, btnAdd);

        HBox kpis = new HBox(12);
        kpis.getChildren().addAll(
                miniKpi("248","Total utilisateurs",Theme.ACCENT),
                miniKpi("42","Enseignants",Theme.GREEN),
                miniKpi("198","Étudiants",Theme.ACCENT3),
                miniKpi("8","Gestionnaires",Theme.ACCENT4)
        );

        VBox tableCard = new VBox(0);
        tableCard.setStyle(Theme.card());
        HBox ch = new HBox(14);
        ch.setStyle(Theme.cardHeader()); ch.setAlignment(Pos.CENTER_LEFT);
        TextField search = new TextField();
        search.setPromptText("🔍 Rechercher un utilisateur..."); Theme.applyFieldFocus(search); search.setPrefWidth(250);
        HBox.setHgrow(search, Priority.ALWAYS);
        ComboBox<String> roleFilter = new ComboBox<>();
        roleFilter.getItems().addAll("Tous les rôles","ADMIN","GESTIONNAIRE","ENSEIGNANT","ETUDIANT");
        roleFilter.setValue("Tous les rôles"); roleFilter.setStyle(Theme.field());
        ch.getChildren().addAll(search, roleFilter);

        TableView<URow> table = new TableView<>();
        table.setStyle(Theme.table() + " -fx-pref-height:380;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        TableColumn<URow, String> c1 = col("Nom complet","nom",160);
        TableColumn<URow, String> c2 = col("Email","email",200);
        TableColumn<URow, String> c3 = col("Rôle","role",130);
        TableColumn<URow, String> c4 = col("Département","dept",130);
        TableColumn<URow, String> c5 = col("Statut","statut",90);

        c3.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setGraphic(null); return; }
                Label l = new Label(item);
                String color = switch (item) {
                    case "ADMIN" -> Theme.ACCENT4;
                    case "GESTIONNAIRE" -> Theme.ACCENT;
                    case "ENSEIGNANT" -> Theme.GREEN;
                    default -> Theme.ACCENT2;
                };
                l.setStyle("-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + color + "; " +
                        "-fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:12;");
                setGraphic(l); setText(null);
            }
        });

        c5.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setStyle("Actif".equals(item) ? "-fx-text-fill:" + Theme.GREEN + "; -fx-font-weight:700;" : "-fx-text-fill:" + Theme.RED + "; -fx-font-weight:700;");
            }
        });

        TableColumn<URow, Void> cAct = new TableColumn<>("Actions");
        cAct.setPrefWidth(110);
        cAct.setCellFactory(tc -> new TableCell<>() {
            final Button edit = new Button("✏️");
            final Button del = new Button("🗑️");
            final HBox box = new HBox(6, edit, del);
            { edit.setStyle(Theme.btnGhost() + " -fx-font-size:12px; -fx-padding:4 8;");
                del.setStyle(Theme.btnDanger() + " -fx-font-size:12px; -fx-padding:4 8;");
                del.setOnAction(e -> { getTableRow().setStyle("-fx-opacity:0.4;"); del.setDisable(true); }); }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });

        table.getColumns().addAll(c1, c2, c3, c4, c5, cAct);
        // [BUGFIX] Chargement depuis la base de données (et non liste fictive hardcodée)
        ObservableList<URow> data = FXCollections.observableArrayList();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT u.nom, u.prenom, u.email, u.role, " +
                "COALESCE(d.nom, '—') AS departement, " +
                "CASE WHEN u.actif=1 THEN 'Actif' ELSE 'Inactif' END AS statut " +
                "FROM utilisateurs u " +
                "LEFT JOIN departements d ON u.departement_id = d.id " +
                "ORDER BY u.role, u.nom, u.prenom");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String nomComplet = rs.getString("nom") + " " + rs.getString("prenom");
                data.add(new URow(nomComplet, rs.getString("email"), rs.getString("role"),
                                  rs.getString("departement"), rs.getString("statut")));
            }
        } catch (SQLException e) {
            System.err.println("[UsersPage] Chargement utilisateurs : " + e.getMessage());
        }
        table.setItems(data);

        search.textProperty().addListener((o, ov, nv) -> {
            String q = nv == null ? "" : nv.toLowerCase();
            table.setItems(data.filtered(r -> q.isEmpty() ||
                    r.getNom().toLowerCase().contains(q) || r.getEmail().toLowerCase().contains(q)));
        });
        roleFilter.setOnAction(e -> {
            String rf = roleFilter.getValue();
            table.setItems("Tous les rôles".equals(rf) ? data : data.filtered(r -> r.getRole().equals(rf)));
        });

        VBox tbody = new VBox(table);
        tbody.setPadding(new Insets(10));
        tableCard.getChildren().addAll(ch, tbody);
        root.getChildren().addAll(header, kpis, tableCard);
        return root;
    }

    private HBox miniKpi(String v, String l, String color) {
        HBox box = new HBox(10); box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(14,18,14,18));
        box.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:12; " +
                "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1;");
        Label val = new Label(v);
        val.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:24px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
        Label lbl = new Label(l);
        lbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-weight:600;");
        box.getChildren().addAll(val, lbl); HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private <T> TableColumn<T, String> col(String t, String p, int w) {
        TableColumn<T, String> c = new TableColumn<>(t);
        c.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>(p));
        c.setPrefWidth(w); return c;
    }

    public static class URow {
        private final SimpleStringProperty nom, email, role, dept, statut;
        public URow(String n, String e, String r, String d, String s) {
            nom=new SimpleStringProperty(n); email=new SimpleStringProperty(e);
            role=new SimpleStringProperty(r); dept=new SimpleStringProperty(d); statut=new SimpleStringProperty(s);
        }
        public String getNom(){return nom.get();} public String getEmail(){return email.get();}
        public String getRole(){return role.get();} public String getDept(){return dept.get();}
        public String getStatut(){return statut.get();}
    }
}