package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.*;

public class SallesPage {
    private final HelloApplication app;
    public SallesPage(HelloApplication app) { this.app = app; }

    public Pane build() {
        VBox root = new VBox(24);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color: " + Theme.BG + ";");

        // Header
        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        VBox hLeft = new VBox(3);
        Label title = new Label("🏛️ Salles & Réservations");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Consultez et réservez les salles disponibles");
        sub.setStyle(Theme.subtitle());
        hLeft.getChildren().addAll(title, sub);
        HBox.setHgrow(hLeft, Priority.ALWAYS);
        Button btnAdd = new Button("+ Réserver une salle");
        btnAdd.setStyle(Theme.btnPrimary());
        Theme.applyHover(btnAdd, Theme.btnPrimary(), Theme.btnPrimaryHover());
        btnAdd.setOnAction(e -> {
            // Ouvrir sans présélection — la salle sera choisie dans le formulaire depuis la BD
            new ReservationForm(null).show();
        });
        header.getChildren().addAll(hLeft, btnAdd);

        // Search + filter
        HBox filterRow = new HBox(12);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        TextField search = new TextField();
        search.setPromptText("🔍  Chercher par numéro, type...");
        Theme.applyFieldFocus(search);
        search.setPrefWidth(280);
        ComboBox<String> typeFilter = new ComboBox<>();
        typeFilter.getItems().addAll("Tous les types", "Amphithéâtre", "Salle TD", "Salle TP", "Salle Informatique", "Laboratoire");
        typeFilter.setValue("Tous les types");
        typeFilter.setStyle(Theme.field());
        ComboBox<String> statutFilter = new ComboBox<>();
        statutFilter.getItems().addAll("Tous les statuts", "Disponible", "Occupée");
        statutFilter.setValue("Tous les statuts");
        statutFilter.setStyle(Theme.field());
        filterRow.getChildren().addAll(search, typeFilter, statutFilter);

        // Tableau
        TableView<SalleRowFull> table = new TableView<>();
        table.setStyle(Theme.table());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        VBox.setVgrow(table, Priority.ALWAYS);
        table.setMinHeight(400);

        TableColumn<SalleRowFull, String> cNum = styledCol("Numéro", "numero", 100);
        TableColumn<SalleRowFull, String> cType = styledCol("Type", "type", 160);
        TableColumn<SalleRowFull, String> cCap = styledCol("Capacité", "capacite", 90);
        TableColumn<SalleRowFull, String> cBat = styledCol("Bâtiment", "batiment", 130);
        TableColumn<SalleRowFull, String> cEquip = styledCol("Équipements", "equipements", 200);
        TableColumn<SalleRowFull, String> cStat = styledCol("Statut", "statut", 110);

        cStat.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setStyle("Disponible".equals(item)
                        ? "-fx-text-fill:" + Theme.GREEN + "; -fx-font-weight:700;"
                        : "-fx-text-fill:" + Theme.RED + "; -fx-font-weight:700;");
            }
        });

        TableColumn<SalleRowFull, Void> cAction = new TableColumn<>("Actions");
        cAction.setPrefWidth(160);
        cAction.setCellFactory(tc -> new TableCell<>() {
            final Button resBtn = new Button("📌 Réserver");
            { resBtn.setStyle(Theme.btnPrimary() + " -fx-font-size:11px; -fx-padding:5 10;");
                resBtn.setOnAction(e -> {
                    SalleRowFull row = getTableRow().getItem();
                    if (row != null) {
                        Salle s = new Salle(row.getId(), row.getNumero(), Integer.parseInt(row.getCapacite()), row.getType());
                        new ReservationForm(s).show();
                    }
                }); }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : resBtn);
            }
        });

        table.getColumns().addAll(cNum, cType, cCap, cBat, cEquip, cStat, cAction);

        ObservableList<SalleRowFull> allData = FXCollections.observableArrayList();
        loadSalles(allData);
        table.setItems(allData);

        // Filtres
        search.textProperty().addListener((o, ov, nv) -> applyFilter(allData, table, nv, typeFilter.getValue(), statutFilter.getValue()));
        typeFilter.setOnAction(e -> applyFilter(allData, table, search.getText(), typeFilter.getValue(), statutFilter.getValue()));
        statutFilter.setOnAction(e -> applyFilter(allData, table, search.getText(), typeFilter.getValue(), statutFilter.getValue()));

        root.getChildren().addAll(header, filterRow, table);
        return root;
    }

    private void applyFilter(ObservableList<SalleRowFull> all, TableView<SalleRowFull> t, String txt, String type, String stat) {
        String q = txt == null ? "" : txt.toLowerCase();
        ObservableList<SalleRowFull> filtered = all.filtered(r ->
                (q.isEmpty() || r.getNumero().toLowerCase().contains(q) || r.getType().toLowerCase().contains(q)) &&
                        ("Tous les types".equals(type) || r.getType().equals(type)) &&
                        ("Tous les statuts".equals(stat) || r.getStatut().equals(stat))
        );
        t.setItems(filtered);
    }

    private void loadSalles(ObservableList<SalleRowFull> data) {
        try (Connection c = DatabaseConnection.getConnection();
             ResultSet rs = c.createStatement().executeQuery(
                     "SELECT s.id, s.numero, s.type_salle, s.capacite, COALESCE(b.nom,'—') AS batiment, " +
                             "COALESCE(GROUP_CONCAT(e.nom SEPARATOR ', '),'Aucun') AS equip, " +
                             "CASE WHEN EXISTS(SELECT 1 FROM reservations_ponctuelles r WHERE r.salle_id=s.id AND r.statut='VALIDEE' AND r.date_reservation=CURDATE() AND CURTIME() BETWEEN r.heure_debut AND r.heure_fin) THEN 'Occupée' ELSE 'Disponible' END AS statut " +
                             "FROM salles s LEFT JOIN batiments b ON s.batiment_id=b.id " +
                             "LEFT JOIN salle_equipement se ON s.id=se.salle_id LEFT JOIN equipements e ON se.equipement_id=e.id " +
                             "GROUP BY s.id ORDER BY s.numero")) {
            while (rs.next())
                data.add(new SalleRowFull(rs.getInt("id"),rs.getString("numero"),rs.getString("type_salle"),
                        String.valueOf(rs.getInt("capacite")),rs.getString("batiment"),rs.getString("equip"),rs.getString("statut")));
        } catch (Exception e) {
            // [BUGFIX] Plus de données fictives — liste vide si BD inaccessible
            System.err.println("[SallesPage] Chargement salles : " + e.getMessage());
        }
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private <T> TableColumn<T, String> styledCol(String title, String prop, int w) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>(prop));
        c.setPrefWidth(w);
        return c;
    }

    public static class SalleRowFull {
        private final int id;
        private final SimpleStringProperty numero, type, capacite, batiment, equipements, statut;
        public SalleRowFull(int id, String n, String t, String c, String b, String e, String s) {
            this.id=id;
            numero=new SimpleStringProperty(n); type=new SimpleStringProperty(t);
            capacite=new SimpleStringProperty(c); batiment=new SimpleStringProperty(b);
            equipements=new SimpleStringProperty(e); statut=new SimpleStringProperty(s);
        }
        public int getId() { return id; }
        public String getNumero() { return numero.get(); }
        public String getType() { return type.get(); }
        public String getCapacite() { return capacite.get(); }
        public String getBatiment() { return batiment.get(); }
        public String getEquipements() { return equipements.get(); }
        public String getStatut() { return statut.get(); }
    }
}