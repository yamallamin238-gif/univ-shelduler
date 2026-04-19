package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.UserSession;
import com.univ.univscheduler.NotificationService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.sql.*;
import java.time.LocalTime;
import java.util.*;

public class GestionEmploiDuTempsPage extends Stage {

    public GestionEmploiDuTempsPage() {
        setTitle("Gestion de l'Emploi du Temps");
        setWidth(1200);
        setHeight(800);
        centerOnScreen();

        // Vérification rôle (double sécurité)
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null || (!"GESTIONNAIRE".equals(user.getRole()) && !"ADMIN".equals(user.getRole()))) {
            new Alert(Alert.AlertType.ERROR, "Accès refusé"
            ).showAndWait();
            close();
            return;
        }

        TabPane tabPane = new TabPane();

        // Onglet 1 : Liste des cours existants
        Tab tabListe = new Tab("Liste des cours");
        tabListe.setContent(creerOngletListeCours());
        tabPane.getTabs().add(tabListe);

        // Onglet 2 : Créer un nouveau cours
        Tab tabCreer = new Tab("Créer un cours");
        tabCreer.setContent(creerOngletCreerCours());
        tabPane.getTabs().add(tabCreer);

        // Onglet 3 : Résoudre conflits (simple liste pour l'instant)
        Tab tabConflits = new Tab("Résoudre conflits");
        tabConflits.setContent(creerOngletConflits());
        tabPane.getTabs().add(tabConflits);

        VBox root = new VBox(tabPane);
        root.setPadding(new Insets(20));

        setScene(new Scene(root));
        show();
    }

    // Onglet : Liste des cours existants + modifier/supprimer
    private VBox creerOngletListeCours() {
        TableView<CoursTableItem> table = new TableView<>();
        ObservableList<CoursTableItem> data = FXCollections.observableArrayList();

        TableColumn<CoursTableItem, String> colNiveau = new TableColumn<>("Niveau");
        colNiveau.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().niveau));

        TableColumn<CoursTableItem, String> colMatiere = new TableColumn<>("Matière");
        colMatiere.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().matiere));

        TableColumn<CoursTableItem, String> colProf = new TableColumn<>("Enseignant");
        colProf.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().prof));

        TableColumn<CoursTableItem, String> colGroupe = new TableColumn<>("Groupe");
        colGroupe.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().groupe));

        TableColumn<CoursTableItem, String> colJour = new TableColumn<>("Jour");
        colJour.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().jour));

        TableColumn<CoursTableItem, String> colHeure = new TableColumn<>("Heure");
        colHeure.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().heure));

        TableColumn<CoursTableItem, String> colSalle = new TableColumn<>("Salle");
        colSalle.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().salle));

        TableColumn<CoursTableItem, String> colPublie = new TableColumn<>("Publié");
        colPublie.setCellValueFactory(cell ->
            new SimpleStringProperty(cell.getValue().publie ? "✅ Oui" : "⏳ Non"));
        colPublie.setCellFactory(col -> new javafx.scene.control.TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                setStyle(v.startsWith("✅")
                    ? "-fx-text-fill:#10b981; -fx-font-weight:700;"
                    : "-fx-text-fill:#f59e0b; -fx-font-weight:700;");
            }
        });

        table.getColumns().addAll(colNiveau, colMatiere, colProf, colGroupe, colJour, colHeure, colSalle, colPublie);
        table.setItems(data);

        chargerListeCours(data);

        Button btnSupprimer = new Button("Supprimer sélectionné");
        btnSupprimer.setOnAction(e -> {
            CoursTableItem selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) return;
            // Avertissement si le cours est déjà publié
            String msg = selected.publie
                ? "⚠️ Ce cours est déjà PUBLIÉ (visible par les étudiants).\nSupprimer quand même ?"
                : "Supprimer le cours « " + selected.matiere + " » — " + selected.groupe + " ?";
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.YES, ButtonType.NO);
            confirm.setHeaderText("Confirmer la suppression");
            confirm.showAndWait().ifPresent(bt -> {
                if (bt == ButtonType.YES) {
                    supprimerCours(selected.id);
                    chargerListeCours(data);
                }
            });
        });

        Button btnModifier = new Button("Modifier sélectionné");
        btnModifier.setOnAction(e -> {
            CoursTableItem selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                new Alert(Alert.AlertType.WARNING, "Sélectionnez un cours à modifier.").showAndWait();
                return;
            }

            // Formulaire de modification
            Dialog<ButtonType> dlg = new Dialog<>();
            dlg.setTitle("Modifier le cours #" + selected.id);
            dlg.setHeaderText(selected.matiere + " — " + selected.groupe);
            dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            dlg.getDialogPane().setStyle("-fx-background-color:#1a1a2e;");

            GridPane grd = new GridPane();
            grd.setHgap(14); grd.setVgap(12);
            grd.setPadding(new Insets(18));

            // Salle
            ComboBox<String> cbSalle = new ComboBox<>();
            cbSalle.setPromptText("Salle (optionnelle)");
            chargerSalles(cbSalle);
            // Pré-sélectionner la salle actuelle
            if (selected.salle != null && !selected.salle.equals("—")) {
                cbSalle.getItems().stream()
                    .filter(s -> s.startsWith(selected.salle))
                    .findFirst().ifPresent(cbSalle::setValue);
            }

            // Type de cours
            ComboBox<String> cbType = new ComboBox<>(
                FXCollections.observableArrayList("CM", "TD", "TP"));
            cbType.setValue(selected.matiere.contains("TP") ? "TP"
                          : selected.matiere.contains("TD") ? "TD" : "CM");

            // Publié
            CheckBox chkPublie = new CheckBox("Publier ce cours");
            chkPublie.setStyle("-fx-text-fill:#e0e0e0;");

            // Charger l'état actuel (publie, type_cours)
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                    "SELECT publie, type_cours FROM cours WHERE id=? LIMIT 1")) {
                ps.setInt(1, selected.id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        chkPublie.setSelected(rs.getInt("publie") == 1);
                        cbType.setValue(rs.getString("type_cours"));
                    }
                }
            } catch (SQLException ex) {
                System.err.println("[Modifier cours] " + ex.getMessage());
            }

            grd.add(new Label("Type de cours :") {{ setStyle("-fx-text-fill:#e0e0e0;"); }}, 0, 0);
            grd.add(cbType, 1, 0);
            grd.add(new Label("Salle :") {{ setStyle("-fx-text-fill:#e0e0e0;"); }}, 0, 1);
            grd.add(cbSalle, 1, 1);
            grd.add(chkPublie, 1, 2);
            dlg.getDialogPane().setContent(grd);

            dlg.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                try (Connection conn = DatabaseConnection.getConnection()) {
                    // Résoudre la salle sélectionnée → id
                    Integer salleId = null;
                    if (cbSalle.getValue() != null) {
                        int idxPar = cbSalle.getValue().lastIndexOf("(ID: ");
                        if (idxPar >= 0) {
                            String idStr = cbSalle.getValue()
                                .substring(idxPar + 5, cbSalle.getValue().length() - 1);
                            try { salleId = Integer.parseInt(idStr); } catch (NumberFormatException ignored) {}
                        }
                    }
                    String sql;
                    if (salleId != null) {
                        try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE cours SET type_cours=?, publie=?, salle_id=? WHERE id=?")) {
                            ps.setString(1, cbType.getValue());
                            ps.setInt(2, chkPublie.isSelected() ? 1 : 0);
                            ps.setInt(3, salleId);
                            ps.setInt(4, selected.id);
                            ps.executeUpdate();
                        }
                    } else {
                        try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE cours SET type_cours=?, publie=? WHERE id=?")) {
                            ps.setString(1, cbType.getValue());
                            ps.setInt(2, chkPublie.isSelected() ? 1 : 0);
                            ps.setInt(3, selected.id);
                            ps.executeUpdate();
                        }
                    }
                    new Alert(Alert.AlertType.INFORMATION,
                        "✅ Cours #" + selected.id + " mis à jour.").showAndWait();
                    chargerListeCours(data);
                } catch (SQLException ex) {
                    new Alert(Alert.AlertType.ERROR,
                        "Erreur modification : " + ex.getMessage()).showAndWait();
                }
            });
        });

        // ── Bouton : Publier par niveau (L1 → M2) ──
        Label lblPub = new Label("Publier par classe :");
        lblPub.setStyle("-fx-text-fill:#e0e0e0; -fx-font-weight:700;");
        ComboBox<String> cbNivPub = new ComboBox<>();
        cbNivPub.getItems().addAll("Toutes", "L1", "L2", "L3", "M1", "M2");
        cbNivPub.setValue("Toutes");
        Button btnPublierNiv = new Button("📢 Publier");
        btnPublierNiv.setStyle("-fx-background-color:#3b82f6; -fx-text-fill:white; -fx-font-weight:700; -fx-background-radius:8;");
        btnPublierNiv.setOnAction(e -> {
            String niv = cbNivPub.getValue();
            String sqlPub = "Toutes".equals(niv)
                ? "UPDATE cours SET publie=1 WHERE actif=1"
                : "UPDATE cours c JOIN groupes g ON c.groupe_id=g.id SET c.publie=1 WHERE c.actif=1 AND g.niveau=?";
            try (Connection conn = com.univ.univscheduler.db.DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sqlPub)) {
                if (!"Toutes".equals(niv)) ps.setString(1, niv);
                int n = ps.executeUpdate();
                new Alert(Alert.AlertType.INFORMATION,
                    "✅ " + n + " cours publiés" + ("Toutes".equals(niv) ? "" : " pour " + niv)).showAndWait();
                chargerListeCours(data);
                // Notifier les étudiants et enseignants concernés
                String sqlNotif = "Toutes".equals(niv)
                    ? "SELECT DISTINCT g.id, g.nom FROM groupes g JOIN cours c ON c.groupe_id=g.id WHERE c.actif=1 AND c.publie=1"
                    : "SELECT DISTINCT g.id, g.nom FROM groupes g JOIN cours c ON c.groupe_id=g.id WHERE c.actif=1 AND c.publie=1 AND g.niveau=?";
                try (PreparedStatement ps2 = conn.prepareStatement(sqlNotif)) {
                    if (!"Toutes".equals(niv)) ps2.setString(1, niv);
                    try (java.sql.ResultSet rs = ps2.executeQuery()) {
                        while (rs.next()) {
                            int gid = rs.getInt("id");
                            String gnom = rs.getString("nom");
                            NotificationService.envoyerAGroupe(gid,
                                "📅 Emploi du temps publié — " + gnom,
                                "Votre emploi du temps est maintenant consultable.",
                                NotificationService.Type.INFO);
                        }
                    }
                }
            } catch (java.sql.SQLException ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur publication : " + ex.getMessage()).showAndWait();
            }
        });

        HBox pubRow = new HBox(10, lblPub, cbNivPub, btnPublierNiv);
        pubRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        HBox boutons = new HBox(20, btnModifier, btnSupprimer);
        boutons.setAlignment(Pos.CENTER);

        VBox content = new VBox(20, table, pubRow, boutons);
        content.setPadding(new Insets(20));

        return content;
    }

    private void chargerListeCours(ObservableList<CoursTableItem> data) {
        new Thread(() -> {
            List<CoursTableItem> items = new ArrayList<>();
            String sql = """
                SELECT c.id, m.nom AS matiere, CONCAT(u.prenom, ' ', u.nom) AS prof,
                       g.nom AS groupe, g.niveau AS niveau, cr.jour_semaine AS jour,
                       CONCAT(cr.heure_debut, ' - ', cr.heure_fin) AS heure,
                       s.numero AS salle, c.publie AS publie
                FROM cours c
                JOIN matieres m ON c.matiere_id = m.id
                JOIN utilisateurs u ON c.enseignant_id = u.id
                JOIN groupes g ON c.groupe_id = g.id
                JOIN creneaux cr ON c.creneau_id = cr.id
                LEFT JOIN salles s ON c.salle_id = s.id
                WHERE c.actif = 1
                ORDER BY g.niveau, g.nom, cr.jour_semaine, cr.heure_debut
                """;
            try (Connection conn = DatabaseConnection.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    CoursTableItem item = new CoursTableItem();
                    item.id      = rs.getInt("id");
                    item.matiere = rs.getString("matiere");
                    item.prof    = rs.getString("prof");
                    item.groupe  = rs.getString("groupe");
                    item.niveau  = rs.getString("niveau") != null ? rs.getString("niveau") : "—";
                    item.jour    = rs.getString("jour");
                    item.heure   = rs.getString("heure");
                    item.salle   = rs.getString("salle") != null ? rs.getString("salle") : "Non assignée";
                    item.publie  = rs.getInt("publie") == 1;
                    items.add(item);
                }
            } catch (SQLException e) {
                javafx.application.Platform.runLater(() ->
                    new Alert(Alert.AlertType.ERROR, "Erreur chargement").showAndWait());
            }
            javafx.application.Platform.runLater(() -> {
                data.clear();
                data.addAll(items);
            });
        }, "cours-loader").start();
    }

    private void supprimerCours(int coursId) {
        // [BUGFIX-V6] Soft delete : actif=0, publie=0 — conserve l'historique BD
        String sql = "UPDATE cours SET actif=0, publie=0 WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, coursId);
            ps.executeUpdate();
        } catch (SQLException e) {
            new Alert(Alert.AlertType.ERROR, "Erreur suppression").showAndWait();
        }
    }

    // Onglet : Créer un nouveau cours
    private VBox creerOngletCreerCours() {
        GridPane form = new GridPane();
        form.setHgap(20);
        form.setVgap(15);
        form.setPadding(new Insets(20));

        Label lblMatiere = new Label("Matière");
        ComboBox<String> cbMatiere = new ComboBox<>();
        chargerMatieres(cbMatiere);

        Label lblProf = new Label("Enseignant");
        ComboBox<String> cbProf = new ComboBox<>();
        chargerEnseignants(cbProf);

        Label lblType = new Label("Type de cours");
        ComboBox<String> cbType = new ComboBox<>(FXCollections.observableArrayList("CM", "TD", "TP"));
        cbType.setValue("CM");

        Label lblGroupe = new Label("Groupe");
        ComboBox<String> cbGroupe = new ComboBox<>();
        chargerGroupes(cbGroupe);

        Label lblJour = new Label("Jour");
        ComboBox<String> cbJour = new ComboBox<>(FXCollections.observableArrayList(
                "LUNDI", "MARDI", "MERCREDI", "JEUDI", "VENDREDI", "SAMEDI"));

        Label lblHeureDebut = new Label("Heure début");
        Spinner<Integer> spHeure = new Spinner<>(8, 19, 8);
        Spinner<Integer> spMinute = new Spinner<>(0, 59, 0, 5);

        Label lblDuree = new Label("Durée (min)");
        Spinner<Integer> spDuree = new Spinner<>(60, 240, 90, 30);

        Label lblSalle = new Label("Salle (optionnelle)");
        ComboBox<String> cbSalle = new ComboBox<>();
        chargerSalles(cbSalle);

        Button btnCreer = new Button("Créer le cours");
        btnCreer.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 16px;");

        btnCreer.setOnAction(e -> {
            // Validation des champs obligatoires
            if (cbMatiere.getValue() == null || cbProf.getValue() == null
                    || cbGroupe.getValue() == null || cbJour.getValue() == null) {
                new Alert(Alert.AlertType.WARNING, "Veuillez remplir tous les champs obligatoires (Matière, Enseignant, Groupe, Jour).").showAndWait();
                return;
            }

            // Extraire les IDs depuis le format "Nom (ID: X)"
            int matiereId  = extraireId(cbMatiere.getValue());
            int profId     = extraireId(cbProf.getValue());
            int groupeId   = extraireId(cbGroupe.getValue());
            int salleId    = cbSalle.getValue() != null ? extraireId(cbSalle.getValue()) : -1;
            String jour    = cbJour.getValue();
            String type    = cbType.getValue() != null ? cbType.getValue() : "CM";

            // Construire heure_debut et heure_fin
            int hh = spHeure.getValue(), mm = spMinute.getValue(), dureeMin = spDuree.getValue();
            LocalTime debut = LocalTime.of(hh, mm);
            LocalTime fin   = debut.plusMinutes(dureeMin);
            String hDebutStr = debut.toString() + ":00";
            String hFinStr   = fin.toString()   + ":00";

            try (Connection conn = DatabaseConnection.getConnection()) {
                // 1. Trouver ou créer le créneau
                int creneauId = -1;
                try (PreparedStatement psC = conn.prepareStatement(
                        "SELECT id FROM creneaux WHERE jour_semaine=? AND heure_debut=? AND heure_fin=? LIMIT 1")) {
                    psC.setString(1, jour); psC.setString(2, hDebutStr); psC.setString(3, hFinStr);
                    ResultSet rs = psC.executeQuery();
                    if (rs.next()) creneauId = rs.getInt(1);
                }
                if (creneauId == -1) {
                    try (PreparedStatement psI = conn.prepareStatement(
                            "INSERT INTO creneaux (jour_semaine, heure_debut, heure_fin) VALUES (?,?,?)",
                            Statement.RETURN_GENERATED_KEYS)) {
                        psI.setString(1, jour); psI.setString(2, hDebutStr); psI.setString(3, hFinStr);
                        psI.executeUpdate();
                        ResultSet rk = psI.getGeneratedKeys();
                        if (rk.next()) creneauId = rk.getInt(1);
                    }
                }
                if (creneauId == -1) { new Alert(Alert.AlertType.ERROR, "Impossible de créer le créneau.").showAndWait(); return; }

                // 2. Insérer le cours (publie=0 : le gestionnaire doit le publier explicitement)
                String sqlIns = "INSERT INTO cours (matiere_id, enseignant_id, groupe_id, salle_id, creneau_id, type_cours, source_generation, actif, publie) VALUES (?,?,?,?,?,?,'MANUEL',1,0)";
                int newCoursId = -1;
                try (PreparedStatement psIns = conn.prepareStatement(sqlIns, Statement.RETURN_GENERATED_KEYS)) {
                    psIns.setInt(1, matiereId);
                    psIns.setInt(2, profId);
                    psIns.setInt(3, groupeId);
                    if (salleId > 0) psIns.setInt(4, salleId); else psIns.setNull(4, Types.INTEGER);
                    psIns.setInt(5, creneauId);
                    psIns.setString(6, type);
                    psIns.executeUpdate();
                    try (ResultSet rk = psIns.getGeneratedKeys()) {
                        if (rk.next()) newCoursId = rk.getInt(1);
                    }
                }

                // 3. Notifier le professeur + les étudiants du groupe ciblé (pas tous les étudiants)
                String nomProf    = cbProf.getValue().replaceAll("\\s*\\(ID:.*\\)", "");
                String nomMatiere = cbMatiere.getValue().replaceAll("\\s*\\(ID:.*\\)", "");
                NotificationService.envoyer(profId,
                    "📚 Nouveau cours assigné",
                    "Vous avez un nouveau cours : " + nomMatiere + " — " + jour + " " + debut.toString().substring(0, 5),
                    NotificationService.Type.INFO);
                // Notifier uniquement les étudiants du groupe concerné
                if (groupeId > 0) {
                    NotificationService.envoyerAGroupe(groupeId,
                        "📅 Nouveau cours ajouté",
                        nomMatiere + " — " + jour + " " + debut.toString().substring(0, 5) + " avec " + nomProf + " (en attente de publication)",
                        NotificationService.Type.INFO);
                }

                new Alert(Alert.AlertType.INFORMATION, "✅ Cours créé et professeur notifié !").showAndWait();
            } catch (SQLException ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur lors de la création : " + ex.getMessage()).showAndWait();
            }
        });

        form.add(lblMatiere, 0, 0);
        form.add(cbMatiere, 1, 0);
        form.add(lblProf, 0, 1);
        form.add(cbProf, 1, 1);
        form.add(lblType, 0, 2);
        form.add(cbType, 1, 2);
        form.add(lblGroupe, 0, 3);
        form.add(cbGroupe, 1, 3);
        form.add(lblJour, 0, 4);
        form.add(cbJour, 1, 4);
        form.add(lblHeureDebut, 0, 5);
        form.add(new HBox(10, spHeure, new Label("h"), spMinute, new Label("min")), 1, 5);
        form.add(lblDuree, 0, 6);
        form.add(spDuree, 1, 6);
        form.add(lblSalle, 0, 7);
        form.add(cbSalle, 1, 7);
        form.add(btnCreer, 1, 8);

        return new VBox(form);
    }

    // Méthodes helpers pour charger ComboBox
    /** Extrait l'entier depuis "Nom (ID: 42)" → 42 */
    private int extraireId(String valeur) {
        if (valeur == null) return -1;
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\(ID:\\s*(\\d+)\\)").matcher(valeur);
            return m.find() ? Integer.parseInt(m.group(1)) : -1;
        } catch (NumberFormatException e) { return -1; }
    }

    private void chargerMatieres(ComboBox<String> cb) {
        chargerCombo(cb, "SELECT code, nom FROM matieres ORDER BY nom", "code", "nom");
    }

    private void chargerEnseignants(ComboBox<String> cb) {
        chargerCombo(cb, "SELECT id, CONCAT(prenom, ' ', nom) AS nom FROM utilisateurs WHERE role = 'ENSEIGNANT'", "id", "nom");
    }

    private void chargerGroupes(ComboBox<String> cb) {
        chargerCombo(cb, "SELECT id, nom FROM groupes ORDER BY nom", "id", "nom");
    }

    private void chargerSalles(ComboBox<String> cb) {
        chargerCombo(cb, "SELECT id, numero FROM salles ORDER BY numero", "id", "numero");
    }

    private void chargerCombo(ComboBox<String> cb, String sql, String idCol, String nomCol) {
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                cb.getItems().add(rs.getString(nomCol) + " (ID: " + rs.getInt(idCol) + ")");
            }
        } catch (SQLException e) {
            System.err.println("[GestionEDT] Erreur chargement combo : " + e.getMessage());
            new Alert(Alert.AlertType.WARNING, "Impossible de charger la liste : " + e.getMessage()).show();
        }
    }

    // Onglet : Résoudre conflits — liste des conflits ACTIF avec bouton Résoudre
    private VBox creerOngletConflits() {
        VBox content = new VBox(16);
        content.setPadding(new Insets(20));

        Label titre = new Label("⚠️ Conflits détectés");
        titre.setStyle("-fx-font-size:18px; -fx-font-weight:800;");

        // Table des conflits
        TableView<ConflitItem> table = new TableView<>();
        table.setStyle("-fx-pref-height:380;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("✅ Aucun conflit actif"));

        TableColumn<ConflitItem, String> colType = new TableColumn<>("Type");
        colType.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().typeConflit));

        TableColumn<ConflitItem, String> colDesc = new TableColumn<>("Description");
        colDesc.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().description));
        colDesc.setPrefWidth(280);

        TableColumn<ConflitItem, String> colSalle = new TableColumn<>("Salle");
        colSalle.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().salle));

        TableColumn<ConflitItem, String> colSuggestion = new TableColumn<>("Suggestion IA");
        colSuggestion.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().suggestionIA));
        colSuggestion.setPrefWidth(220);

        table.getColumns().addAll(colType, colDesc, colSalle, colSuggestion);

        // Charger les conflits actifs
        ObservableList<ConflitItem> data = FXCollections.observableArrayList();
        try (Connection conn = DatabaseConnection.getConnection();
             ResultSet rs = conn.createStatement().executeQuery(
                 "SELECT c.id, c.type_conflit, c.description, c.suggestion_ia, " +
                 "s.numero AS salle FROM conflits c " +
                 "LEFT JOIN salles s ON c.salle_id = s.id " +
                 "WHERE c.statut = 'ACTIF' ORDER BY c.created_at DESC")) {
            while (rs.next()) {
                ConflitItem ci = new ConflitItem();
                ci.id          = rs.getInt("id");
                ci.typeConflit = rs.getString("type_conflit");
                ci.description = rs.getString("description");
                ci.salle       = rs.getString("salle") != null ? rs.getString("salle") : "—";
                ci.suggestionIA= rs.getString("suggestion_ia") != null ? rs.getString("suggestion_ia") : "—";
                data.add(ci);
            }
        } catch (SQLException e) {
            System.err.println("[Conflits] Erreur chargement : " + e.getMessage());
        }
        table.setItems(data);

        // Bouton Marquer comme résolu
        Button btnResoudre = new Button("✅ Marquer comme résolu");
        btnResoudre.setStyle("-fx-background-color:#10b981; -fx-text-fill:white; -fx-font-size:13px; -fx-padding:9 20; -fx-background-radius:9;");
        btnResoudre.setOnAction(e -> {
            ConflitItem selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                new Alert(Alert.AlertType.WARNING, "Sélectionnez un conflit à résoudre.").showAndWait();
                return;
            }
            int updated = DatabaseConnection.update(
                "UPDATE conflits SET statut='RESOLU', date_resolution=NOW() WHERE id=?",
                selected.id);
            if (updated > 0) {
                data.remove(selected);
                new Alert(Alert.AlertType.INFORMATION, "✅ Conflit #" + selected.id + " marqué comme résolu.").showAndWait();
            } else {
                new Alert(Alert.AlertType.ERROR, "Impossible de mettre à jour le conflit.").showAndWait();
            }
        });

        Button btnIgnorer = new Button("🗑️ Ignorer");
        btnIgnorer.setStyle("-fx-background-color:#ef4444; -fx-text-fill:white; -fx-font-size:13px; -fx-padding:9 20; -fx-background-radius:9;");
        btnIgnorer.setOnAction(e -> {
            ConflitItem selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) return;
            int updated = DatabaseConnection.update(
                "UPDATE conflits SET statut='IGNORE' WHERE id=?", selected.id);
            if (updated > 0) data.remove(selected);
        });

        HBox actions = new HBox(12, btnResoudre, btnIgnorer);
        Label kpi = new Label("Conflits actifs : " + data.size());
        kpi.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" +
            (data.isEmpty() ? "#10b981" : "#f59e0b") + ";");

        content.getChildren().addAll(titre, kpi, table, actions);
        return content;
    }

    private static class ConflitItem {
        int id;
        String typeConflit, description, salle, suggestionIA;
    }

    private static class CoursTableItem {
        int id;
        String matiere;
        String prof;
        String groupe;
        String niveau;
        String jour;
        String heure;
        String salle;
        boolean publie;
    }
}
