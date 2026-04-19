package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.NotificationService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import javafx.stage.Stage;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * UNIV-SCHEDULER — Planning des Examens
 * Vue calendrier et tableau des examens planifiés.
 * Accessible à tous — Création par Gestionnaire/Admin.
 */
public class ExamensPage {

    private final HelloApplication app;
    private TableView<ExamRow> table;
    private Label lblPlanifie, lblConfirme, lblTotal, lblProchain7;

    public ExamensPage(HelloApplication app) { this.app = app; }

    public Pane build() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null) return new VBox();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("📝 Planning des Examens");
        title.setStyle(Theme.title(20));
        Label sub = new Label("Calendrier officiel des examens — Semestre 2 — 2025-2026");
        sub.setStyle(Theme.subtitle());

        // KPIs
        HBox kpis = new HBox(16);
        lblTotal    = kpiCard("…", "Examens au total",     Theme.ACCENT,  kpis);
        lblConfirme = kpiCard("…", "Confirmés",            Theme.GREEN,   kpis);
        lblPlanifie = kpiCard("…", "En planification",     Theme.YELLOW,  kpis);
        lblProchain7= kpiCard("…", "Prochains 7 jours",    Theme.ACCENT4, kpis);

        // Filtres
        HBox filterBar = new HBox(12);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setPadding(new Insets(12, 16, 12, 16));
        filterBar.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:10; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:10; -fx-border-width:1;");

        ComboBox<String> cbType = new ComboBox<>();
        cbType.getItems().addAll("Tous types", "CC", "DS", "EXAM_FINAL", "RATTRAPAGE", "SOUTENANCE");
        cbType.setValue("Tous types");
        cbType.setStyle(Theme.field() + " -fx-pref-width:160;");

        DatePicker dpDe = new DatePicker(LocalDate.now());
        DatePicker dpA  = new DatePicker(LocalDate.now().plusMonths(2));
        dpDe.setStyle(Theme.field() + " -fx-pref-width:140;");
        dpA.setStyle(Theme.field()  + " -fx-pref-width:140;");

        Button btnFilter = new Button("🔍 Filtrer");
        btnFilter.setStyle(Theme.btnPrimary() + " -fx-font-size:12px; -fx-padding:7 16;");

        Button btnRefresh = new Button("🔄");
        btnRefresh.setStyle(Theme.btnGhost() + " -fx-padding:7 12;");
        btnRefresh.setOnAction(e -> charger(user));

        filterBar.getChildren().addAll(
            lbl("Type :"), cbType,
            lbl("Du :"), dpDe,
            lbl("Au :"), dpA,
            btnFilter, btnRefresh
        );
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        filterBar.getChildren().add(1, sp);

        // Bouton créer
        if (user.isAdmin() || user.isGestionnaire()) {
            Button btnCreer = new Button("➕ Planifier un examen");
            btnCreer.setStyle(Theme.btnPrimary() + " -fx-font-size:12px; -fx-padding:8 18;");
            btnCreer.setOnAction(e -> showCreateDialog(user));
            filterBar.getChildren().add(0, btnCreer);
        }

        // Table
        VBox card = new VBox(0);
        card.setStyle(Theme.card());

        HBox ch = new HBox(10);
        ch.setStyle(Theme.cardHeader()); ch.setAlignment(Pos.CENTER_LEFT);
        Label ctitle = new Label("Examens planifiés");
        ctitle.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        ch.getChildren().add(ctitle);

        table = buildTable();
        VBox tbody = new VBox(table);
        tbody.setPadding(new Insets(14));
        card.getChildren().addAll(ch, tbody);

        root.getChildren().addAll(title, sub, kpis, filterBar, card);

        btnFilter.setOnAction(e -> chargerFiltré(user, cbType.getValue(), dpDe.getValue(), dpA.getValue()));
        charger(user);
        return root;
    }

    // ════ TABLE ════
    @SuppressWarnings({"unchecked","rawtypes"})
    private TableView<ExamRow> buildTable() {
        TableView<ExamRow> t = new TableView<>();
        t.setStyle(Theme.table() + " -fx-pref-height:420;");
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Label empty = new Label("📝 Aucun examen planifié");
        empty.setStyle("-fx-text-fill:" + Theme.TEXT3 + "; -fx-font-size:13px;");
        t.setPlaceholder(empty);

        TableColumn<ExamRow,String> cDate    = col("Date",       "date",     100);
        TableColumn<ExamRow,String> cMatiere = col("Matière",    "matiere",  160);
        TableColumn<ExamRow,String> cGroupe  = col("Groupe",     "groupe",    90);
        TableColumn<ExamRow,String> cSalle   = col("Salle",      "salle",     80);
        TableColumn<ExamRow,String> cHoraire = col("Horaire",    "horaire",  110);
        TableColumn<ExamRow,String> cType    = col("Type",       "type",      90);
        TableColumn<ExamRow,String> cInscrits= col("Inscrits",   "inscrits",  75);
        TableColumn<ExamRow,String> cStatut  = col("Statut",     "statut",    90);

        // Coloration statut
        cStatut.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty); if (empty || v == null) { setText(null); return; }
                setText(v);
                setStyle(switch (v) {
                    case "CONFIRME"  -> "-fx-text-fill:" + Theme.GREEN  + "; -fx-font-weight:800;";
                    case "PLANIFIE"  -> "-fx-text-fill:" + Theme.YELLOW + "; -fx-font-weight:800;";
                    case "ANNULE"    -> "-fx-text-fill:" + Theme.RED    + "; -fx-font-weight:800;";
                    default          -> "";
                });
            }
        });

        // Coloration type
        cType.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty); if (empty || v == null) { setText(null); return; }
                setText(v);
                String col = switch (v) {
                    case "EXAM_FINAL"  -> Theme.ACCENT3;
                    case "DS"          -> Theme.ACCENT;
                    case "RATTRAPAGE"  -> Theme.YELLOW;
                    case "SOUTENANCE"  -> Theme.ACCENT4;
                    default            -> Theme.TEXT2;
                };
                setStyle("-fx-text-fill:" + col + "; -fx-font-weight:700;");
            }
        });

        t.getColumns().addAll(cDate, cMatiere, cGroupe, cSalle, cHoraire, cType, cInscrits, cStatut);
        return t;
    }

    private TableColumn<ExamRow,String> col(String name, String prop, double w) {
        TableColumn<ExamRow,String> c = new TableColumn<>(name);
        c.setPrefWidth(w);
        c.setCellValueFactory(d -> switch (prop) {
            case "date"     -> d.getValue().dateP();
            case "matiere"  -> d.getValue().matiereP();
            case "groupe"   -> d.getValue().groupeP();
            case "salle"    -> d.getValue().salleP();
            case "horaire"  -> d.getValue().horaireP();
            case "type"     -> d.getValue().typeP();
            case "inscrits" -> d.getValue().inscritsP();
            case "statut"   -> d.getValue().statutP();
            default         -> new SimpleStringProperty("");
        });
        return c;
    }

    // ════ CHARGEMENT ════
    private void charger(Utilisateur user) {
        chargerFiltré(user, "Tous types", LocalDate.now(), LocalDate.now().plusMonths(3));
    }

    private void chargerFiltré(Utilisateur user, String type, LocalDate de, LocalDate a) {
        new Thread(() -> {
            ObservableList<ExamRow> rows = FXCollections.observableArrayList();
            int cntTotal = 0, cntConfirme = 0, cntPlanifie = 0, cnt7j = 0;
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            DateTimeFormatter hFmt = DateTimeFormatter.ofPattern("HH:mm");

            String sql = """
                SELECT
                  pe.date_examen, pe.heure_debut, pe.heure_fin,
                  pe.type_examen, pe.nb_inscrits, pe.statut,
                  m.nom AS matiere, g.nom AS groupe,
                  COALESCE(s.numero,'—') AS salle
                FROM planning_examens pe
                JOIN matieres m ON pe.matiere_id = m.id
                JOIN groupes  g ON pe.groupe_id  = g.id
                LEFT JOIN salles s ON pe.salle_id = s.id
                WHERE pe.date_examen BETWEEN ? AND ?
                """ +
                (!"Tous types".equals(type) ? " AND pe.type_examen = ?" : "") +
                " ORDER BY pe.date_examen, pe.heure_debut";

            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setDate(1, java.sql.Date.valueOf(de));
                ps.setDate(2, java.sql.Date.valueOf(a));
                if (!"Tous types".equals(type)) ps.setString(3, type);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    String date    = rs.getDate("date_examen").toLocalDate().format(fmt);
                    String hDebut  = rs.getTime("heure_debut").toLocalTime().format(hFmt);
                    String hFin    = rs.getTime("heure_fin").toLocalTime().format(hFmt);
                    String statut  = rs.getString("statut");
                    rows.add(new ExamRow(
                        date, rs.getString("matiere"), rs.getString("groupe"),
                        rs.getString("salle"), hDebut + " – " + hFin,
                        rs.getString("type_examen"), String.valueOf(rs.getInt("nb_inscrits")),
                        statut
                    ));
                    cntTotal++;
                    if ("CONFIRME".equals(statut)) cntConfirme++;
                    else if ("PLANIFIE".equals(statut)) cntPlanifie++;
                    // Prochains 7 jours
                    try {
                        LocalDate examDate = rs.getDate("date_examen").toLocalDate();
                        LocalDate today = LocalDate.now();
                        if (!examDate.isBefore(today) && !examDate.isAfter(today.plusDays(7))) cnt7j++;
                    } catch (Exception ignored) {}
                }
            } catch (SQLException e) {
                System.err.println("[ExamensPage] " + e.getMessage());
                rows = demoRows(fmt);
                cntTotal = rows.size(); cntConfirme = 2; cntPlanifie = 3; cnt7j = 1;
            }

            final int fT = cntTotal, fC = cntConfirme, fP = cntPlanifie, f7 = cnt7j;
            final ObservableList<ExamRow> finalRows = rows;
            Platform.runLater(() -> {
                table.setItems(finalRows);
                lblTotal.setText(String.valueOf(fT));
                lblConfirme.setText(String.valueOf(fC));
                lblPlanifie.setText(String.valueOf(fP));
                lblProchain7.setText(String.valueOf(f7));
            });
        }, "examens-load").start();
    }

    // ════ DIALOG CREATION ════
    private void showCreateDialog(Utilisateur user) {
        Stage d = new Stage();
        d.setTitle("Planifier un examen");
        d.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        d.setWidth(520); d.setHeight(620);

        VBox root = new VBox(12);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label title = new Label("📝 Nouvel examen");
        title.setStyle(Theme.title(16));

        // ── ComboBoxes peuplées depuis la BD ──
        ComboBox<String> cbMatiere = new ComboBox<>();
        cbMatiere.setPromptText("Sélectionner une matière…");
        cbMatiere.setStyle(Theme.field()); cbMatiere.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> cbGroupe = new ComboBox<>();
        cbGroupe.setPromptText("Sélectionner un groupe…");
        cbGroupe.setStyle(Theme.field()); cbGroupe.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> cbSalle = new ComboBox<>();
        cbSalle.setPromptText("Sélectionner une salle…");
        cbSalle.setStyle(Theme.field()); cbSalle.setMaxWidth(Double.MAX_VALUE);

        // Chargement BD dans un thread pour éviter de bloquer l'UI
        new Thread(() -> {
            try (Connection conn = DatabaseConnection.getConnection()) {
                // Matières
                java.util.List<String> matieres = new java.util.ArrayList<>();
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SELECT id, nom FROM matieres ORDER BY nom")) {
                    while (rs.next()) matieres.add(rs.getInt("id") + "|" + rs.getString("nom"));
                }
                // Groupes
                java.util.List<String> groupes = new java.util.ArrayList<>();
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SELECT id, nom FROM groupes ORDER BY nom")) {
                    while (rs.next()) groupes.add(rs.getInt("id") + "|" + rs.getString("nom"));
                }
                // Salles
                java.util.List<String> salles = new java.util.ArrayList<>();
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SELECT id, numero, capacite FROM salles ORDER BY numero")) {
                    while (rs.next())
                        salles.add(rs.getInt("id") + "|" + rs.getString("numero") + " (cap. " + rs.getInt("capacite") + ")");
                }
                javafx.application.Platform.runLater(() -> {
                    cbMatiere.getItems().addAll(matieres);
                    cbGroupe.getItems().addAll(groupes);
                    cbSalle.getItems().addAll(salles);
                    if (!matieres.isEmpty()) cbMatiere.getSelectionModel().selectFirst();
                    if (!groupes.isEmpty())  cbGroupe.getSelectionModel().selectFirst();
                    if (!salles.isEmpty())   cbSalle.getSelectionModel().selectFirst();
                });
            } catch (Exception ex) {
                System.err.println("[ExamensPage] Chargement dialog : " + ex.getMessage());
            }
        }, "examens-dialog-load").start();

        ComboBox<String> cbType = new ComboBox<>();
        cbType.getItems().addAll("CC","DS","EXAM_FINAL","RATTRAPAGE","SOUTENANCE");
        cbType.setValue("DS"); cbType.setStyle(Theme.field()); cbType.setMaxWidth(Double.MAX_VALUE);

        DatePicker dp = new DatePicker(LocalDate.now().plusDays(14));
        dp.setStyle(Theme.field());

        Spinner<Integer> spHD = new Spinner<>(6, 20, 8);  spHD.setEditable(true);
        Spinner<Integer> spHF = new Spinner<>(7, 21, 10); spHF.setEditable(true);

        TextField tfNb = new TextField("30"); tfNb.setStyle(Theme.field());
        Theme.applyFieldFocus(tfNb);

        Button btnSave = new Button("💾 Enregistrer");
        btnSave.setStyle(Theme.btnPrimary() + " -fx-font-size:13px; -fx-padding:10 24;");
        btnSave.setOnAction(e -> {
            if (cbMatiere.getValue() == null || cbGroupe.getValue() == null) {
                new Alert(Alert.AlertType.WARNING, "Veuillez sélectionner une matière et un groupe.").showAndWait();
                return;
            }
            if (dp.getValue() == null) {
                new Alert(Alert.AlertType.WARNING, "Veuillez sélectionner une date.").showAndWait();
                return;
            }
            if (spHF.getValue() <= spHD.getValue()) {
                new Alert(Alert.AlertType.WARNING, "L'heure de fin doit être après l'heure de début.").showAndWait();
                return;
            }
            try {
                int matiereId = Integer.parseInt(cbMatiere.getValue().split("\\|")[0]);
                int groupeId  = Integer.parseInt(cbGroupe.getValue().split("\\|")[0]);
                Integer salleId = cbSalle.getValue() != null
                    ? Integer.parseInt(cbSalle.getValue().split("\\|")[0]) : null;
                int nbInscrits = Integer.parseInt(tfNb.getText().trim());

                int ok = DatabaseConnection.update(
                    "INSERT INTO planning_examens (matiere_id,groupe_id,salle_id,date_examen," +
                    "heure_debut,heure_fin,type_examen,nb_inscrits,statut) VALUES (?,?,?,?,?,?,?,?,'PLANIFIE')",
                    matiereId,
                    groupeId,
                    salleId,
                    java.sql.Date.valueOf(dp.getValue()),
                    java.sql.Time.valueOf(spHD.getValue() + ":00:00"),
                    java.sql.Time.valueOf(spHF.getValue() + ":00:00"),
                    cbType.getValue(),
                    nbInscrits
                );
                if (ok > 0) {
                    // Notifier les étudiants et les professeurs du groupe
                    String nomMatiere = cbMatiere.getValue().contains("|")
                        ? cbMatiere.getValue().split("\\|")[1].trim()
                        : cbMatiere.getValue();
                    String nomGroupe = cbGroupe.getValue().contains("|")
                        ? cbGroupe.getValue().split("\\|")[1].trim()
                        : cbGroupe.getValue();
                    String dateStr = dp.getValue() != null ? dp.getValue().toString() : "";
                    NotificationService.envoyerARole("ETUDIANT",
                        "📋 Examen planifié — " + nomMatiere,
                        "Un examen " + cbType.getValue() + " de " + nomMatiere +
                        " pour le groupe " + nomGroupe + " est prévu le " + dateStr +
                        " à " + spHD.getValue() + "h.",
                        NotificationService.Type.AVERTISSEMENT);
                    NotificationService.envoyerARole("ENSEIGNANT",
                        "📋 Examen planifié — " + nomMatiere,
                        "Un examen " + cbType.getValue() + " de " + nomMatiere +
                        " pour le groupe " + nomGroupe + " est prévu le " + dateStr + ".",
                        NotificationService.Type.INFO);
                    d.close();
                    charger(user);
                } else {
                    new Alert(Alert.AlertType.ERROR, "Erreur lors de l'enregistrement.").showAndWait();
                }
            } catch (NumberFormatException ex) {
                new Alert(Alert.AlertType.WARNING, "Nombre d'inscrits invalide.").showAndWait();
            }
        });

        Button btnAnnuler = new Button("Annuler");
        btnAnnuler.setStyle(Theme.btnGhost());
        btnAnnuler.setOnAction(e -> d.close());

        HBox btnRow = new HBox(12, btnSave, btnAnnuler);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        root.getChildren().addAll(title,
            lbl("Matière"),          cbMatiere,
            lbl("Groupe / Classe"),  cbGroupe,
            lbl("Salle"),            cbSalle,
            lbl("Type d'examen"),    cbType,
            lbl("Date"),             dp,
            new HBox(16, new VBox(4, lbl("Heure début"), spHD), new VBox(4, lbl("Heure fin"), spHF)),
            lbl("Nombre d'inscrits"), tfNb,
            btnRow
        );
        d.setScene(new javafx.scene.Scene(root));
        d.show();
    }

    // ════ HELPERS ════
    private Label kpiCard(String val, String label, String color, HBox parent) {
        HBox box = new HBox(12); box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(14, 18, 14, 18));
        box.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:12; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1;");
        HBox.setHgrow(box, Priority.ALWAYS);
        Label v = new Label(val); v.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:26px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
        Label l = new Label(label); l.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-weight:600;");
        box.getChildren().addAll(v, l);
        parent.getChildren().add(box);
        return v;
    }
    private Label lbl(String t) { Label l = new Label(t); l.setStyle(Theme.label()); return l; }

    private ObservableList<ExamRow> demoRows(DateTimeFormatter fmt) {
        // [BUGFIX] Plus de données fictives en fallback
        System.err.println("[ExamensPage] BD inaccessible — liste vide retournée.");
        return FXCollections.observableArrayList();
    }

    // ════ DTO ════
    static class ExamRow {
        private final SimpleStringProperty date, matiere, groupe, salle, horaire, type, inscrits, statut;
        ExamRow(String date, String matiere, String groupe, String salle,
                String horaire, String type, String inscrits, String statut) {
            this.date = new SimpleStringProperty(date);
            this.matiere = new SimpleStringProperty(matiere);
            this.groupe = new SimpleStringProperty(groupe);
            this.salle = new SimpleStringProperty(salle);
            this.horaire = new SimpleStringProperty(horaire);
            this.type = new SimpleStringProperty(type);
            this.inscrits = new SimpleStringProperty(inscrits);
            this.statut = new SimpleStringProperty(statut);
        }
        public SimpleStringProperty dateP()     { return date; }
        public SimpleStringProperty matiereP()  { return matiere; }
        public SimpleStringProperty groupeP()   { return groupe; }
        public SimpleStringProperty salleP()    { return salle; }
        public SimpleStringProperty horaireP()  { return horaire; }
        public SimpleStringProperty typeP()     { return type; }
        public SimpleStringProperty inscritsP() { return inscrits; }
        public SimpleStringProperty statutP()   { return statut; }
    }
}
