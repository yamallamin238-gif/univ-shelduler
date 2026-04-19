package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.UserSession;
import com.univ.univscheduler.NotificationService;
import javafx.beans.property.SimpleIntegerProperty;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class PendingReservationsPage extends Stage {

    private final ObservableList<PendingReservation> pendingList = FXCollections.observableArrayList();

    public PendingReservationsPage() {
        // VÉRIFICATION STRICTE DU RÔLE – UNIQUEMENT GESTIONNAIRE
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();

        if (user == null || !"GESTIONNAIRE".equals(user.getRole())) {
            new Alert(Alert.AlertType.ERROR,
                    "Accès refusé"
            )
                    .showAndWait();
            close();
            return;  // Arrête immédiatement la construction de la fenêtre
        }

        // Seul un gestionnaire peut arriver ici
        setTitle("Réservations en attente de validation");
        setWidth(1200);
        setHeight(750);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #f0f9ff, #e0f2fe);");

        Label titre = new Label("Réservations en attente");
        titre.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");

        TableView<PendingReservation> table = new TableView<>();
        table.setPlaceholder(new Label("Aucune réservation en attente"));

        TableColumn<PendingReservation, String> colSalle = new TableColumn<>("Salle");
        colSalle.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().salleNumero));

        TableColumn<PendingReservation, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().jour));

        TableColumn<PendingReservation, String> colHeure = new TableColumn<>("Début");
        colHeure.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().heureDebut));

        TableColumn<PendingReservation, Integer> colDuree = new TableColumn<>("Durée (min)");
        colDuree.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().duree).asObject());

        TableColumn<PendingReservation, String> colMotif = new TableColumn<>("Motif");
        colMotif.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().motif));

        TableColumn<PendingReservation, String> colDemandeur = new TableColumn<>("Demandé par");
        colDemandeur.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().creePar));

        table.getColumns().addAll(colSalle, colDate, colHeure, colDuree, colMotif, colDemandeur);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        chargerReservationsEnAttente(table);

        Button btnValider = new Button("Valider sélectionnée");
        btnValider.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 16px; -fx-padding: 10 30;");
        btnValider.setOnAction(e -> handleValidation(table, btnValider));

        Button btnRefuser = new Button("Refuser sélectionnée");
        btnRefuser.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-size: 16px; -fx-padding: 10 30;");
        btnRefuser.setOnAction(e -> {
            PendingReservation selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) {
                changerStatut(selected.id, "REFUSEE");
                chargerReservationsEnAttente(table);
                showAlert(Alert.AlertType.INFORMATION, "Refusée", "Réservation refusée.");
            } else {
                showAlert(Alert.AlertType.WARNING, "Sélection requise", "Veuillez sélectionner une réservation.");
            }
        });

        HBox actions = new HBox(20, btnValider, btnRefuser);
        actions.setAlignment(Pos.CENTER);

        root.getChildren().addAll(titre, table, actions);

        setScene(new Scene(root));
        show();
    }

    private void handleValidation(TableView<PendingReservation> table, Button btnValider) {
        PendingReservation selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Sélection requise", "Veuillez sélectionner une réservation.");
            return;
        }

        btnValider.setDisable(true);

        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter heureFmt = DateTimeFormatter.ofPattern("HH:mm");

        LocalDate date = LocalDate.parse(selected.jour, dateFmt);
        LocalTime heure = LocalTime.parse(selected.heureDebut, heureFmt);
        int duree = selected.duree;

        int salleId = getSalleIdFromNumero(selected.salleNumero);
        if (salleId <= 0) {
            showAlert(Alert.AlertType.ERROR, "Erreur", "Impossible de trouver la salle.");
            btnValider.setDisable(false);
            return;
        }

        boolean isExam = estExamen(selected.motif);

        String conflits = getConflitsAvecCoursReguliers(salleId, date, heure, duree);

        if (!conflits.isEmpty()) {
            if (isExam) {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                confirm.setTitle("Conflit – EXAMEN prioritaire ?");
                confirm.setHeaderText("Cette réservation semble être un EXAMEN.");
                confirm.setContentText(conflits + "\n\nVoulez-vous FORCER la validation ?\n" +
                        "(Les cours concernés devront être déplacés manuellement)");
                confirm.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);

                if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                    changerStatut(selected.id, "VALIDEE");
                    chargerReservationsEnAttente(table);
                    showAlert(Alert.AlertType.INFORMATION, "Validée", "Examen validé avec priorité.");
                }
            } else {
                showAlert(Alert.AlertType.WARNING, "Conflit détecté", conflits + "\n\nValidation refusée.");
            }
        } else {
            changerStatut(selected.id, "VALIDEE");
            chargerReservationsEnAttente(table);
            showAlert(Alert.AlertType.INFORMATION, "Validée", "Réservation validée avec succès.");
        }

        btnValider.setDisable(false);
    }

    private boolean estExamen(String motif) {
        if (motif == null || motif.trim().isEmpty()) return false;
        String m = motif.toUpperCase();
        return m.contains("EXAMEN") || m.contains("PARTIEL") || m.contains("CONTROLE") ||
                m.contains("DS") || m.contains("CC") || m.contains("EVAL") ||
                m.contains("ORAL") || m.contains("SOUTENANCE") || m.contains("TEST") ||
                m.contains("CONCOURS") || m.contains("BAC") || m.contains("CAPES");
    }

    private String getConflitsAvecCoursReguliers(int salleId, LocalDate date, LocalTime debut, int dureeMinutes) {
        LocalDateTime debutProp = LocalDateTime.of(date, debut);
        LocalDateTime finProp = debutProp.plusMinutes(dureeMinutes);

        String jourSemaine = mapDayOfWeek(date.getDayOfWeek().name());

        if (jourSemaine == null) return "";

        String sql = """
            SELECT 
                m.nom AS matiere,
                CONCAT(u.prenom, ' ', u.nom) AS enseignant,
                g.nom AS groupe,
                TIME_FORMAT(cr.heure_debut, '%H:%i') AS h_debut,
                TIME_FORMAT(cr.heure_fin, '%H:%i') AS h_fin
            FROM cours c
            JOIN matieres m ON c.matiere_id = m.id
            JOIN utilisateurs u ON c.enseignant_id = u.id
            JOIN groupes g ON c.groupe_id = g.id
            JOIN creneaux cr ON c.creneau_id = cr.id
            WHERE c.salle_id = ?
              AND cr.jour_semaine = ?
              AND cr.heure_debut < ?
              AND ? < ADDTIME(cr.heure_debut, TIMEDIFF(cr.heure_fin, cr.heure_debut))
            """;

        StringBuilder sb = new StringBuilder();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, salleId);
            ps.setString(2, jourSemaine);
            ps.setTime(3, Time.valueOf(finProp.toLocalTime()));
            ps.setTime(4, Time.valueOf(debutProp.toLocalTime()));

            ResultSet rs = ps.executeQuery();
            int count = 0;

            while (rs.next()) {
                count++;
                sb.append(String.format("- %s (%s) – %s – %s à %s\n",
                        rs.getString("matiere"),
                        rs.getString("enseignant"),
                        rs.getString("groupe"),
                        rs.getString("h_debut"),
                        rs.getString("h_fin")));
            }

            if (count == 0) return "";
            return "Conflit(s) détecté(s) avec " + count + " cours régulier(s) :\n\n" + sb;

        } catch (SQLException e) {
            System.err.println("[PendingResa] Erreur vérif conflits : " + e.getMessage());
            return "Erreur lors de la vérification des conflits avec les cours.";
        }
    }

    private String mapDayOfWeek(String javaDay) {
        return switch (javaDay.toUpperCase()) {
            case "MONDAY"    -> "LUNDI";
            case "TUESDAY"   -> "MARDI";
            case "WEDNESDAY" -> "MERCREDI";
            case "THURSDAY"  -> "JEUDI";
            case "FRIDAY"    -> "VENDREDI";
            case "SATURDAY"  -> "SAMEDI";
            default          -> null;
        };
    }

    private int getSalleIdFromNumero(String numero) {
        if (numero == null || numero.equals("—")) return -1;
        String sql = "SELECT id FROM salles WHERE numero = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, numero);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("id");
        } catch (SQLException e) {
            System.err.println("[PendingResa] Erreur getSalleId : " + e.getMessage());
        }
        return -1;
    }

    private void chargerReservationsEnAttente(TableView<PendingReservation> table) {
        pendingList.clear();

        String sql = """
            SELECT r.id, s.numero AS salle_numero, r.date_reservation AS jour, r.heure_debut, r.duree, r.motif, u.email AS cree_par
            FROM reservations_ponctuelles r
            JOIN salles s ON r.salle_id = s.id
            JOIN utilisateurs u ON r.utilisateur_id = u.id
            WHERE r.statut = 'EN_ATTENTE'
            ORDER BY r.date_reservation ASC, r.heure_debut ASC
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            DateTimeFormatter heureFmt = DateTimeFormatter.ofPattern("HH:mm");

            while (rs.next()) {
                PendingReservation res = new PendingReservation();
                res.id = rs.getInt("id");
                res.salleNumero = rs.getString("salle_numero") != null ? rs.getString("salle_numero") : "—";
                res.jour = rs.getDate("jour") != null ? rs.getDate("jour").toLocalDate().format(dateFmt) : "—";
                res.heureDebut = rs.getTime("heure_debut") != null ? rs.getTime("heure_debut").toLocalTime().format(heureFmt) : "—";
                res.duree = rs.getInt("duree");
                res.motif = rs.getString("motif") != null ? rs.getString("motif") : "—";
                res.creePar = rs.getString("cree_par") != null ? rs.getString("cree_par") : "—";
                pendingList.add(res);
            }

            table.setItems(pendingList);

        } catch (SQLException e) {
            System.err.println("[PendingResa] Erreur chargement réservations : " + e.getMessage());
            showAlert(Alert.AlertType.ERROR, "Erreur de chargement", "Impossible de charger les réservations.\n" + e.getMessage());
        }
    }

    private void changerStatut(int reservationId, String nouveauStatut) {
        Utilisateur admin = UserSession.getInstance().getUtilisateurConnecte();
        String sql = "UPDATE reservations_ponctuelles SET statut=?, validee_par=?, date_validation=NOW() WHERE id=?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nouveauStatut);
            if (admin != null) ps.setInt(2, admin.getId()); else ps.setNull(2, java.sql.Types.INTEGER);
            ps.setInt(3, reservationId);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                showAlert(Alert.AlertType.WARNING, "Aucune modification", "Réservation non trouvée.");
                return;
            }
            // Notifier le demandeur
            try (PreparedStatement psInfo = conn.prepareStatement(
                    "SELECT r.utilisateur_id, s.numero AS salle, r.date_reservation, r.heure_debut " +
                    "FROM reservations_ponctuelles r JOIN salles s ON r.salle_id=s.id WHERE r.id=?")) {
                psInfo.setInt(1, reservationId);
                ResultSet rs = psInfo.executeQuery();
                if (rs.next()) {
                    int demandeurId = rs.getInt("utilisateur_id");
                    String salle    = rs.getString("salle");
                    String date     = rs.getString("date_reservation");
                    String heure    = rs.getString("heure_debut");
                    boolean valide  = "VALIDEE".equals(nouveauStatut);
                    NotificationService.envoyer(demandeurId,
                        valide ? "✅ Réservation validée" : "❌ Réservation refusée",
                        "Votre réservation de la salle " + salle + " le " + date + " à " + heure +
                        (valide ? " a été validée." : " a été refusée."),
                        valide ? NotificationService.Type.SUCCES : NotificationService.Type.ERREUR);
                }
            }
        } catch (SQLException e) {
            showAlert(Alert.AlertType.ERROR, "Erreur mise à jour", e.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private static class PendingReservation {
        int id;
        String salleNumero;
        String jour;
        String heureDebut;
        int duree;
        String motif;
        String creePar;
    }
}