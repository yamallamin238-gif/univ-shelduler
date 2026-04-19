package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.NotificationService;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ListeCoursPage extends Stage {

    private final ObservableList<CoursTableRow> coursList = FXCollections.observableArrayList();

    public ListeCoursPage() {
        setTitle("Liste des cours - Gestionnaire");
        setWidth(1200);
        setHeight(700);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: #f8fafc;");

        Label titre = new Label("Liste des cours existants");
        titre.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");

        // TableView
        TableView<CoursTableRow> table = new TableView<>();
        table.setPlaceholder(new Label("Aucun cours trouvé"));

        TableColumn<CoursTableRow, Number> colId = new TableColumn<>("ID");
        colId.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().id));

        TableColumn<CoursTableRow, String> colMatiere = new TableColumn<>("Matière");
        colMatiere.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().matiere));

        TableColumn<CoursTableRow, String> colGroupe = new TableColumn<>("Groupe");
        colGroupe.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().groupe));

        TableColumn<CoursTableRow, String> colEnseignant = new TableColumn<>("Enseignant");
        colEnseignant.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().enseignant));

        TableColumn<CoursTableRow, String> colType = new TableColumn<>("Type");
        colType.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().typeCours));

        TableColumn<CoursTableRow, String> colCreneau = new TableColumn<>("Créneau");
        colCreneau.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().creneau));

        TableColumn<CoursTableRow, String> colSalle = new TableColumn<>("Salle");
        colSalle.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().salle));

        TableColumn<CoursTableRow, Void> colActions = new TableColumn<>("Actions");
        colActions.setCellFactory(param -> new TableCell<>() {
            private final Button btnModifier = new Button("Modifier");
            private final Button btnSupprimer = new Button("Supprimer");

            {
                btnModifier.setStyle("-fx-background-color: #3b82f6; -fx-text-fill: white;");
                btnSupprimer.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white;");

                btnModifier.setOnAction(event -> {
                    CoursTableRow cours = getTableRow().getItem();
                    if (cours == null) return;

                    // Dialogue de modification
                    Dialog<ButtonType> dlg = new Dialog<>();
                    dlg.setTitle("Modifier le cours #" + cours.id);
                    dlg.setHeaderText(cours.matiere + " — " + cours.groupe);
                    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

                    GridPane grid = new GridPane();
                    grid.setHgap(12); grid.setVgap(10);
                    grid.setPadding(new Insets(16));

                    ComboBox<String> cbSalle = new ComboBox<>();
                    cbSalle.setPromptText("Salle (optionnelle)");
                    try (Connection cn = DatabaseConnection.getConnection();
                         Statement st = cn.createStatement();
                         ResultSet rs = st.executeQuery("SELECT id, numero FROM salles ORDER BY numero")) {
                        while (rs.next()) cbSalle.getItems().add(rs.getString("numero") + " (ID: " + rs.getInt("id") + ")");
                    } catch (SQLException ignored) {}
                    // Pré-remplir avec salle actuelle
                    cbSalle.getItems().stream().filter(s -> s.startsWith(cours.salle)).findFirst().ifPresent(cbSalle::setValue);

                    ComboBox<String> cbType = new ComboBox<>();
                    cbType.getItems().addAll("CM", "TD", "TP", "EXAM");
                    cbType.setValue(cours.typeCours);

                    grid.add(new Label("Type de cours :"), 0, 0); grid.add(cbType, 1, 0);
                    grid.add(new Label("Salle :"), 0, 1);         grid.add(cbSalle, 1, 1);
                    dlg.getDialogPane().setContent(grid);

                    dlg.showAndWait().ifPresent(bt -> {
                        if (bt == ButtonType.OK) {
                            int salleId = -1;
                            if (cbSalle.getValue() != null) {
                                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\(ID:\\s*(\\d+)\\)").matcher(cbSalle.getValue());
                                if (m.find()) salleId = Integer.parseInt(m.group(1));
                            }
                            try (Connection cn = DatabaseConnection.getConnection();
                                 PreparedStatement ps = cn.prepareStatement(
                                         "UPDATE cours SET type_cours=?, salle_id=? WHERE id=?")) {
                                ps.setString(1, cbType.getValue());
                                if (salleId > 0) ps.setInt(2, salleId); else ps.setNull(2, Types.INTEGER);
                                ps.setInt(3, cours.id);
                                ps.executeUpdate();
                                // Notifier le professeur du changement
                                try (PreparedStatement psP = cn.prepareStatement(
                                        "SELECT enseignant_id FROM cours WHERE id=?")) {
                                    psP.setInt(1, cours.id);
                                    ResultSet rs = psP.executeQuery();
                                    if (rs.next()) {
                                        NotificationService.envoyer(rs.getInt(1),
                                            "✏️ Cours modifié",
                                            "Votre cours " + cours.matiere + " (" + cours.creneau + ") a été mis à jour.",
                                            NotificationService.Type.AVERTISSEMENT);
                                    }
                                }
                                new Alert(Alert.AlertType.INFORMATION, "✅ Cours mis à jour.").show();
                                chargerCours();
                            } catch (SQLException ex) {
                                new Alert(Alert.AlertType.ERROR, "Erreur : " + ex.getMessage()).show();
                            }
                        }
                    });
                });

                btnSupprimer.setOnAction(event -> {
                    CoursTableRow cours = getTableRow().getItem();
                    if (cours != null) {
                        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                        confirm.setTitle("Supprimer le cours");
                        confirm.setHeaderText("Voulez-vous vraiment supprimer ce cours ?");
                        confirm.setContentText("Cours : " + cours.matiere + " - " + cours.typeCours);
                        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                            supprimerCours(cours.id);
                            chargerCours();
                        }
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    HBox box = new HBox(10, btnModifier, btnSupprimer);
                    setGraphic(box);
                }
            }
        });

        table.getColumns().addAll(colId, colMatiere, colGroupe, colEnseignant, colType, colCreneau, colSalle, colActions);
        table.setItems(coursList);

        Button btnRafraichir = new Button("Rafraîchir la liste");
        btnRafraichir.setOnAction(e -> chargerCours());

        chargerCours(); // Chargement initial

        root.getChildren().addAll(titre, btnRafraichir, table);

        setScene(new Scene(root));
        show();
    }

    private void chargerCours() {
        coursList.clear();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT c.id, m.nom AS matiere, g.nom AS groupe, u.email AS enseignant, " +
                             "c.type_cours, CONCAT(cr.jour_semaine, ' ', TIME_FORMAT(cr.heure_debut, '%H:%i'), ' - ', " +
                             "TIME_FORMAT(cr.heure_fin, '%H:%i')) AS creneau, s.numero AS salle " +
                             "FROM cours c " +
                             "JOIN matieres m ON c.matiere_id = m.id " +
                             "JOIN groupes g ON c.groupe_id = g.id " +
                             "JOIN utilisateurs u ON c.enseignant_id = u.id " +
                             "JOIN creneaux cr ON c.creneau_id = cr.id " +
                             "LEFT JOIN salles s ON c.salle_id = s.id " +
                             "WHERE c.actif = 1 " +
                             "ORDER BY cr.jour_semaine, cr.heure_debut")) {

            while (rs.next()) {
                CoursTableRow row = new CoursTableRow();
                row.id = rs.getInt("id");
                row.matiere = rs.getString("matiere");
                row.groupe = rs.getString("groupe");
                row.enseignant = rs.getString("enseignant");
                row.typeCours = rs.getString("type_cours");
                row.creneau = rs.getString("creneau");
                row.salle = rs.getString("salle") != null ? rs.getString("salle") : "Non assignée";
                coursList.add(row);
            }
        } catch (SQLException e) {
            System.err.println("[ListeCours] Erreur chargement : " + e.getMessage());
            new Alert(Alert.AlertType.ERROR, "Erreur lors du chargement des cours : " + e.getMessage()).show();
        }
    }

    private void supprimerCours(int coursId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            // Récupérer infos avant suppression pour les notifications
            String nomMatiere = ""; String creneau = ""; int profId = -1;
            try (PreparedStatement psInfo = conn.prepareStatement(
                    "SELECT m.nom AS matiere, CONCAT(cr.jour_semaine,' ',TIME_FORMAT(cr.heure_debut,'%H:%i')) AS creneau, c.enseignant_id " +
                    "FROM cours c JOIN matieres m ON c.matiere_id=m.id JOIN creneaux cr ON c.creneau_id=cr.id WHERE c.id=?")) {
                psInfo.setInt(1, coursId);
                ResultSet rs = psInfo.executeQuery();
                if (rs.next()) {
                    nomMatiere = rs.getString("matiere");
                    creneau    = rs.getString("creneau");
                    profId     = rs.getInt("enseignant_id");
                }
            }
            // Supprimer
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM cours WHERE id = ?")) {
                ps.setInt(1, coursId);
                ps.executeUpdate();
            }
            // Notifier professeur et étudiants
            if (profId > 0) {
                NotificationService.envoyer(profId,
                    "🗑️ Cours supprimé",
                    "Votre cours " + nomMatiere + " (" + creneau + ") a été supprimé de l'emploi du temps.",
                    NotificationService.Type.AVERTISSEMENT);
            }
            NotificationService.envoyerARole("ETUDIANT",
                "📅 Cours annulé",
                "Le cours " + nomMatiere + " (" + creneau + ") a été retiré de l'emploi du temps.",
                NotificationService.Type.AVERTISSEMENT);

            new Alert(Alert.AlertType.INFORMATION, "✅ Cours supprimé avec succès").show();
            chargerCours();
        } catch (SQLException e) {
            new Alert(Alert.AlertType.ERROR, "Erreur suppression : " + e.getMessage()).show();
        }
    }

    // Modèle pour chaque ligne du tableau
    private static class CoursTableRow {
        int id;
        String matiere, groupe, enseignant, typeCours, creneau, salle;
    }
}