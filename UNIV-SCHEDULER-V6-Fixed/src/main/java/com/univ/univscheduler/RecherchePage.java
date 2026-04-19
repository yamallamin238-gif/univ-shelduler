package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class RecherchePage {
    private final HelloApplication app;
    private VBox resultatsContainer;

    public RecherchePage(HelloApplication app) { this.app = app; }

    public Pane build() {
        VBox root = new VBox(24);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color: " + Theme.BG + ";");

        Label title = new Label("🔍 Recherche Intelligente de Salles");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Trouvez la salle disponible selon vos critères");
        sub.setStyle(Theme.subtitle());

        HBox mainRow = new HBox(20);

        // Formulaire
        VBox formCard = new VBox(0);
        formCard.setStyle(Theme.card());
        formCard.setMinWidth(300); formCard.setMaxWidth(300);

        VBox formHeader = new VBox(2);
        formHeader.setStyle(Theme.cardHeader());
        formHeader.setPadding(new Insets(14, 18, 12, 18));
        Label fh = new Label("Critères de recherche");
        fh.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        formHeader.getChildren().add(fh);

        VBox form = new VBox(14);
        form.setPadding(new Insets(18));

        DatePicker datePicker = new DatePicker(LocalDate.now());
        datePicker.setStyle(Theme.field()); datePicker.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> heureCombo = new ComboBox<>();
        heureCombo.getItems().addAll("08:00","09:00","09:30","10:00","11:00","11:30","13:00","13:30","14:00","15:00","16:00","17:00");
        heureCombo.setValue("08:00"); heureCombo.setStyle(Theme.field()); heureCombo.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> dureeCombo = new ComboBox<>();
        dureeCombo.getItems().addAll("1h","1h30","2h","3h","4h");
        dureeCombo.setValue("2h"); dureeCombo.setStyle(Theme.field()); dureeCombo.setMaxWidth(Double.MAX_VALUE);

        TextField capField = new TextField("30");
        capField.setPromptText("Capacité minimale"); Theme.applyFieldFocus(capField);

        ComboBox<String> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll("Tous types","Amphithéâtre","Salle TD","Salle TP","Salle Informatique","Laboratoire");
        typeCombo.setValue("Tous types"); typeCombo.setStyle(Theme.field()); typeCombo.setMaxWidth(Double.MAX_VALUE);

        // Équipements
        Label eqLabel = new Label("ÉQUIPEMENTS REQUIS");
        eqLabel.setStyle(Theme.label());
        CheckBox cbVP = new CheckBox("Vidéoprojecteur"); cbVP.setStyle("-fx-text-fill:" + Theme.TEXT2 + ";");
        CheckBox cbClim = new CheckBox("Climatisation"); cbClim.setStyle("-fx-text-fill:" + Theme.TEXT2 + ";");
        CheckBox cbWifi = new CheckBox("WiFi"); cbWifi.setStyle("-fx-text-fill:" + Theme.TEXT2 + ";");
        CheckBox cbTBI = new CheckBox("Tableau interactif"); cbTBI.setStyle("-fx-text-fill:" + Theme.TEXT2 + ";");
        VBox cbBox = new VBox(7, cbVP, cbClim, cbWifi, cbTBI);

        Button btnSearch = new Button("🔍  Lancer la recherche");
        btnSearch.setMaxWidth(Double.MAX_VALUE);
        btnSearch.setStyle(Theme.btnPrimary() + " -fx-font-size:13px; -fx-padding:11;");
        Theme.applyHover(btnSearch, Theme.btnPrimary(), Theme.btnPrimaryHover());

        form.getChildren().addAll(
            fieldGroup("📅 Date", datePicker),
            fieldGroup("🕐 Heure début", heureCombo),
            fieldGroup("⏱️ Durée", dureeCombo),
            fieldGroup("👥 Capacité minimale", capField),
            fieldGroup("🏛️ Type de salle", typeCombo),
            eqLabel, cbBox, btnSearch
        );

        formCard.getChildren().addAll(formHeader, form);

        // Résultats
        VBox resCard = new VBox(0);
        resCard.setStyle(Theme.card());
        HBox.setHgrow(resCard, Priority.ALWAYS);

        HBox resHeader = new HBox(10);
        resHeader.setStyle(Theme.cardHeader());
        resHeader.setAlignment(Pos.CENTER_LEFT);
        Label resTitle = new Label("Résultats");
        resTitle.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox.setHgrow(resTitle, Priority.ALWAYS);
        Label countLbl = new Label("—");
        countLbl.setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + Theme.ACCENT + "; " +
            "-fx-background-color:rgba(61,126,255,0.15); -fx-padding:3 9; -fx-background-radius:12;");
        resHeader.getChildren().addAll(resTitle, countLbl);

        resultatsContainer = new VBox(10);
        resultatsContainer.setPadding(new Insets(16));

        Label placeholder = new Label("Renseignez vos critères et lancez la recherche.\nLes salles disponibles apparaîtront ici.");
        placeholder.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-alignment:center;");
        placeholder.setWrapText(true);
        resultatsContainer.getChildren().add(placeholder);

        ScrollPane scrollRes = new ScrollPane(resultatsContainer);
        scrollRes.setStyle(Theme.scrollPane()); scrollRes.setFitToWidth(true);
        VBox.setVgrow(scrollRes, Priority.ALWAYS);
        resCard.getChildren().addAll(resHeader, scrollRes);

        mainRow.getChildren().addAll(formCard, resCard);

        btnSearch.setOnAction(e -> {
            int cap = 0;
            try { cap = Integer.parseInt(capField.getText()); } catch (Exception ignored) {}
            String type = typeCombo.getValue();
            List<SallesPage.SalleRowFull> results = chercher(cap, type, cbVP.isSelected(), cbClim.isSelected(), cbWifi.isSelected());
            afficherResultats(results, countLbl);
        });

        root.getChildren().addAll(title, sub, mainRow);
        return root;
    }

    private VBox fieldGroup(String lbl, javafx.scene.Node ctrl) {
        VBox g = new VBox(5);
        Label l = new Label(lbl); l.setStyle(Theme.label());
        g.getChildren().addAll(l, ctrl);
        return g;
    }

    private List<SallesPage.SalleRowFull> chercher(int capMin, String type, boolean vp, boolean clim, boolean wifi) {
        List<SallesPage.SalleRowFull> results = new ArrayList<>();
        // [BUGFIX] Requête réelle depuis la base de données (salles + équipements)
        StringBuilder sql = new StringBuilder(
            "SELECT s.id, s.numero, s.type_salle, s.capacite, b.nom AS batiment, " +
            "s.statut, GROUP_CONCAT(DISTINCT e.nom ORDER BY e.nom SEPARATOR ', ') AS equipements " +
            "FROM salles s " +
            "LEFT JOIN batiments b ON s.batiment_id = b.id " +
            "LEFT JOIN salle_equipement se ON s.id = se.salle_id " +
            "LEFT JOIN equipements e ON se.equipement_id = e.id " +
            "WHERE s.statut = 'Disponible' " +
            "AND s.capacite >= ? "
        );
        if (!"Tous types".equals(type)) sql.append("AND s.type_salle = ? ");
        sql.append("GROUP BY s.id, s.numero, s.type_salle, s.capacite, b.nom, s.statut ");
        sql.append("ORDER BY s.capacite DESC");
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setInt(1, capMin);
            if (!"Tous types".equals(type)) ps.setString(2, type);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String equip = rs.getString("equipements") != null ? rs.getString("equipements") : "";
                if (vp   && !equip.toLowerCase().contains("projecteur") && !equip.contains("VP")) continue;
                if (clim && !equip.toLowerCase().contains("climatisation")) continue;
                if (wifi && !equip.toLowerCase().contains("wifi") && !equip.toLowerCase().contains("débit")) continue;
                String bat = rs.getString("batiment") != null ? rs.getString("batiment") : "—";
                results.add(new SallesPage.SalleRowFull(
                    rs.getInt("id"), rs.getString("numero"), rs.getString("type_salle"),
                    String.valueOf(rs.getInt("capacite")), bat, equip, rs.getString("statut")));
            }
        } catch (Exception e) {
            System.err.println("[RecherchePage] chercher: " + e.getMessage());
        }
        return results;
    }

    private void afficherResultats(List<SallesPage.SalleRowFull> results, Label countLbl) {
        resultatsContainer.getChildren().clear();
        countLbl.setText(results.size() + " salle" + (results.size() > 1 ? "s" : ""));

        if (results.isEmpty()) {
            Label empty = new Label("😞 Aucune salle disponible avec ces critères.\nEssayez des critères différents.");
            empty.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + ";");
            empty.setWrapText(true);
            resultatsContainer.getChildren().add(empty);
            return;
        }

        for (SallesPage.SalleRowFull s : results) {
            HBox card = new HBox(14);
            card.setAlignment(Pos.CENTER_LEFT);
            card.setPadding(new Insets(14, 16, 14, 16));
            card.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:12; " +
                "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1; -fx-cursor:hand;");
            card.setOnMouseEntered(e -> card.setStyle("-fx-background-color:" + Theme.SURFACE3 + "; -fx-background-radius:12; " +
                "-fx-border-color:rgba(61,126,255,0.35); -fx-border-radius:12; -fx-border-width:1;"));
            card.setOnMouseExited(e -> card.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:12; " +
                "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1;"));

            VBox info = new VBox(4);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label name = new Label(s.getNumero());
            name.setStyle("-fx-font-size:14px; -fx-font-weight:800; -fx-text-fill:" + Theme.TEXT + ";");
            Label detail = new Label(s.getType() + "  •  " + s.getBatiment() + "  •  " + s.getCapacite() + " places");
            detail.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
            Label equip = new Label("🔌 " + s.getEquipements());
            equip.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
            info.getChildren().addAll(name, detail, equip);

            Label stat = new Label("✅ Disponible");
            stat.setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + Theme.GREEN + "; " +
                "-fx-background-color:rgba(0,200,150,0.12); -fx-padding:3 10; -fx-background-radius:12;");

            Button btn = new Button("Réserver");
            btn.setStyle(Theme.btnPrimary() + " -fx-font-size:11px; -fx-padding:7 14;");
            btn.setOnAction(e -> {
                Salle sl = new Salle(s.getId(), s.getNumero(), Integer.parseInt(s.getCapacite()), s.getType());
                new ReservationForm(sl).show();
            });

            card.getChildren().addAll(info, stat, btn);
            resultatsContainer.getChildren().add(card);
        }
    }
}
