package com.univ.univscheduler;

import com.google.protobuf.Int64Value;
import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.UserSession;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class RechercheSallesPage extends Stage {

    private DatePicker datePicker;
    private ComboBox<String> heureDebutCombo;
    private Spinner<Integer> dureeSpinner;
    private Spinner<Integer> capaciteMinSpinner;
    private CheckBox videoprojecteurCheck;
    private CheckBox climCheck;
    private CheckBox tableauInteractifCheck;
    private ComboBox<String> typeSalleCombo;

    private FlowPane cartesContainer;

    public RechercheSallesPage() {
        setTitle("Recherche de Salles Disponibles");
        setWidth(1200);
        setHeight(800);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(20));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #f0f9ff, #e0f2fe);");

        Label titre = new Label("Trouver une salle libre");
        titre.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");

        GridPane formulaire = creerFormulaireRecherche();

        Button btnRechercher = new Button("Rechercher salles disponibles");
        btnRechercher.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 16px; -fx-padding: 12 40; -fx-background-radius: 30;");
        btnRechercher.setOnAction(e -> rechercherSalles());

        cartesContainer = new FlowPane(20, 20);
        cartesContainer.setAlignment(Pos.TOP_CENTER);
        cartesContainer.setPadding(new Insets(20));

        ScrollPane scrollResultats = new ScrollPane(cartesContainer);
        scrollResultats.setFitToWidth(true);
        scrollResultats.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollResultats.setStyle("-fx-background: transparent;");

        VBox.setVgrow(scrollResultats, Priority.ALWAYS);

        root.getChildren().addAll(titre, formulaire, btnRechercher, scrollResultats);

        setScene(new Scene(root));
        show();
    }

    private GridPane creerFormulaireRecherche() {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));
        grid.setAlignment(Pos.CENTER);

        datePicker = new DatePicker(LocalDate.now());
        grid.add(new Label("Date :"), 0, 0);
        grid.add(datePicker, 1, 0);

        heureDebutCombo = new ComboBox<>();
        List<String> heures = new ArrayList<>();
        for (int h = 7; h <= 20; h++) {
            for (int m = 0; m < 60; m += 15) {
                heures.add(String.format("%02d:%02d", h, m));
            }
        }
        heureDebutCombo.setItems(FXCollections.observableArrayList(heures));
        heureDebutCombo.setValue("08:00");
        grid.add(new Label("Heure de début :"), 0, 1);
        grid.add(heureDebutCombo, 1, 1);

        dureeSpinner = new Spinner<>(30, 240, 90, 15);
        grid.add(new Label("Durée (minutes) :"), 0, 2);
        grid.add(dureeSpinner, 1, 2);

        capaciteMinSpinner = new Spinner<>(10, 200, 20, 5);
        grid.add(new Label("Capacité minimale :"), 0, 3);
        grid.add(capaciteMinSpinner, 1, 3);

        typeSalleCombo = new ComboBox<>(FXCollections.observableArrayList("TD", "TP", "AMPHI", "Tous"));
        typeSalleCombo.setValue("Tous");
        grid.add(new Label("Type de salle :"), 0, 4);
        grid.add(typeSalleCombo, 1, 4);

        VBox equipBox = new VBox(8);
        videoprojecteurCheck = new CheckBox("Vidéoprojecteur");
        climCheck = new CheckBox("Climatisation");
        tableauInteractifCheck = new CheckBox("Tableau interactif");
        equipBox.getChildren().addAll(videoprojecteurCheck, climCheck, tableauInteractifCheck);
        grid.add(new Label("Équipements obligatoires :"), 0, 5);
        grid.add(equipBox, 1, 5);

        return grid;
    }

    private void rechercherSalles() {
        cartesContainer.getChildren().clear();

        LocalDate date = datePicker.getValue();
        if (date == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez une date").show();
            return;
        }

        String heureStr = heureDebutCombo.getValue();
        if (heureStr == null) {
            new Alert(Alert.AlertType.WARNING, "Sélectionnez une heure de début").show();
            return;
        }

        LocalTime debut = LocalTime.parse(heureStr);
        int dureeMin = dureeSpinner.getValue();
        LocalTime fin = debut.plusMinutes(dureeMin);

        int capaciteMin = capaciteMinSpinner.getValue();
        String typeSalle = typeSalleCombo.getValue().equals("Tous") ? null : typeSalleCombo.getValue();

        List<String> equipRequis = new ArrayList<>();
        if (videoprojecteurCheck.isSelected()) equipRequis.add("Vidéoprojecteur");
        if (climCheck.isSelected()) equipRequis.add("Climatisation");
        if (tableauInteractifCheck.isSelected()) equipRequis.add("Tableau interactif");

        List<Salle> resultats = chercherSallesDisponibles(date, debut, fin, capaciteMin, typeSalle, equipRequis);

        if (resultats.isEmpty()) {
            Label vide = new Label("Aucune salle disponible pour ces critères.");
            vide.setStyle("-fx-font-size: 18px; -fx-text-fill: #64748b; -fx-padding: 40;");
            cartesContainer.getChildren().add(vide);
            return;
        }

        for (Salle sd : resultats) {
            cartesContainer.getChildren().add(creerCarteSalle(sd));
        }
    }

    private VBox creerCarteSalle(Salle sd) {
        VBox carte = new VBox(12);
        carte.setPadding(new Insets(20));
        carte.setAlignment(Pos.CENTER_LEFT);
        carte.setPrefWidth(300);
        carte.setStyle("-fx-background-color: white; " +
                "-fx-background-radius: 16; " +
                "-fx-border-radius: 16; " +
                "-fx-border-color: #e2e8f0; " +
                "-fx-border-width: 1;");

        DropShadow shadow = new DropShadow();
        shadow.setColor(Color.rgb(0, 0, 0, 0.12));
        shadow.setRadius(12);
        shadow.setOffsetY(6);
        carte.setEffect(shadow);

        // Hover effect
        String baseStyle = carte.getStyle();
        carte.setOnMouseEntered(e -> carte.setStyle(baseStyle + "-fx-background-color: #f8fafc; -fx-scale-x: 1.04; -fx-scale-y: 1.04;"));
        carte.setOnMouseExited(e -> carte.setStyle(baseStyle));

        // Icône selon type
        String icon = switch (sd.getTypeSalle()) {
            case "TD" -> "📚 ";
            case "TP" -> "🔬 ";
            case "AMPHI" -> "🎤 ";
            default -> "🏛️ ";
        };

        Label lblNumero = new Label(icon + sd.getNumero() + " • " + sd.getBatiment());
        lblNumero.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #1e293b;");

        Label lblDetails = new Label(sd.getCapacite() + " places • " + sd.getTypeSalle());
        lblDetails.setStyle("-fx-font-size: 14px; -fx-text-fill: #64748b;");

        // Nettoyage affichage équipements (on enlève la partie interne "Fin conflit")
        String equipClean = sd.getEquipements();
        if (equipClean.contains(" | Fin conflit:")) {
            equipClean = equipClean.split(" \\| Fin conflit:")[0];
        }
        Label lblEquip = new Label("Équipements : " + (equipClean.isEmpty() ? "Aucun" : equipClean));
        lblEquip.setStyle("-fx-font-size: 13px; -fx-text-fill: #475569; -fx-wrap-text: true;");

        Label lblStatut = new Label(sd.getStatut());
        lblStatut.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-padding: 8 16; -fx-background-radius: 30;");
        if ("Disponible".equals(sd.getStatut())) {
            lblStatut.setStyle(lblStatut.getStyle() + "-fx-background-color: #d1fae5; -fx-text-fill: #065f46;");
        } else {
            lblStatut.setStyle(lblStatut.getStyle() + "-fx-background-color: #fee2e2; -fx-text-fill: #991b1b;");
        }

        // Affichage de l'heure de fin du conflit si occupée
        Label lblFinConflit = null;
        String finConflit = extraireHeureFinConflit(sd.getEquipements());
        if ("Occupée".equals(sd.getStatut()) && finConflit != null) {
            lblFinConflit = new Label("Occupée jusqu'à " + finConflit);
            lblFinConflit.setStyle("-fx-font-size: 13px; -fx-text-fill: #991b1b; -fx-font-style: italic; -fx-padding: 2 0 5 0;");
        }

        // Bouton Réserver
        Button btnReserver = new Button("Réserver maintenant");
        boolean estDisponible = "Disponible".equals(sd.getStatut());
        if (estDisponible) {
            btnReserver.setStyle("-fx-background-color: #3b82f6; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 10 24; -fx-background-radius: 30;");
        } else {
            btnReserver.setStyle("-fx-background-color: #cbd5e1; -fx-text-fill: #64748b; -fx-font-weight: bold; -fx-padding: 10 24; -fx-background-radius: 30; -fx-cursor: default;");
        }
        btnReserver.setDisable(!estDisponible);

        btnReserver.setOnAction(e -> {
            if (estDisponible) {
                ouvrirFormulaireReservation(sd);
            }
        });

        // Ajout des éléments à la carte
        carte.getChildren().addAll(lblNumero, lblDetails, lblEquip, lblStatut);
        if (lblFinConflit != null) {
            carte.getChildren().add(lblFinConflit);
        }
        carte.getChildren().add(btnReserver);

        // Tooltip amélioré pour les salles occupées
        if ("Occupée".equals(sd.getStatut()) && finConflit != null) {
            Tooltip tooltip = new Tooltip("Salle occupée jusqu'à " + finConflit);
            tooltip.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #991b1b; -fx-font-size: 13px;");
            tooltip.setShowDelay(Duration.millis(200));
            tooltip.setHideDelay(Duration.seconds(5));
            carte.getLocalToSceneTransform();
        }
        return carte;
    }

    /**
     * Extrait l'heure de fin du conflit depuis la chaîne equipements
     */
    private String extraireHeureFinConflit(String equipements) {
        if (equipements == null || !equipements.contains("Fin conflit:")) {
            return null;
        }
        String[] parts = equipements.split("Fin conflit: ");
        if (parts.length > 1) {
            String finPart = parts[1].trim();
            if (finPart.length() >= 5) {
                return finPart.substring(0, 5); // HH:mm
            }
        }
        return null;
    }

    private List<Salle> chercherSallesDisponibles(LocalDate date, LocalTime debut, LocalTime fin, int capaciteMin, String typeSalle, List<String> equipRequis) {
        List<Salle> salles = new ArrayList<>();

        StringBuilder sql = new StringBuilder("""
            SELECT s.id, s.numero, b.nom AS batiment, s.capacite, s.type_salle,
                   GROUP_CONCAT(e.nom SEPARATOR ', ') AS equipements,
                   CASE 
                       WHEN EXISTS (
                           SELECT 1 FROM cours c 
                           JOIN creneaux cr ON c.creneau_id = cr.id 
                           WHERE c.salle_id = s.id 
                           AND cr.jour_semaine = ? 
                           AND (
                               (cr.heure_debut < ? AND cr.heure_fin > ?) OR 
                               (cr.heure_debut <= ? AND cr.heure_fin > ?) OR 
                               (cr.heure_fin > ? AND cr.heure_fin <= ?)
                           )
                       ) OR EXISTS (
                           SELECT 1 FROM reservations_ponctuelles rp
                           WHERE rp.salle_id = s.id
                           AND rp.date_reservation = ?
                           AND rp.statut = 'VALIDEE'
                           AND (
                               (rp.heure_debut < ? AND ADDTIME(rp.heure_debut, SEC_TO_TIME(rp.duree * 60)) > ?) OR
                               (rp.heure_debut <= ? AND ADDTIME(rp.heure_debut, SEC_TO_TIME(rp.duree * 60)) > ?) OR
                               (ADDTIME(rp.heure_debut, SEC_TO_TIME(rp.duree * 60)) > ? AND ADDTIME(rp.heure_debut, SEC_TO_TIME(rp.duree * 60)) <= ?)
                           )
                       ) THEN 'Occupée'
                       ELSE 'Disponible'
                   END AS statut,
                   -- Heure de fin du conflit le plus proche
                   COALESCE(
                       (SELECT TIME_FORMAT(cr.heure_fin, '%H:%i')
                        FROM cours c 
                        JOIN creneaux cr ON c.creneau_id = cr.id 
                        WHERE c.salle_id = s.id 
                        AND cr.jour_semaine = ? 
                        AND cr.heure_debut <= ? 
                        ORDER BY cr.heure_fin ASC 
                        LIMIT 1),
                       (SELECT TIME_FORMAT(ADDTIME(rp.heure_debut, SEC_TO_TIME(rp.duree * 60)), '%H:%i')
                        FROM reservations_ponctuelles rp
                        WHERE rp.salle_id = s.id
                        AND rp.date_reservation = ?
                        AND rp.statut = 'VALIDEE'
                        AND rp.heure_debut <= ?
                        ORDER BY ADDTIME(rp.heure_debut, SEC_TO_TIME(rp.duree * 60)) ASC
                        LIMIT 1)
                   ) AS heure_fin_conflit
            FROM salles s
            LEFT JOIN batiments b ON s.batiment_id = b.id
            LEFT JOIN salle_equipement se ON s.id = se.salle_id
            LEFT JOIN equipement e ON se.equipement_id = e.id
            WHERE s.capacite >= ?
            """);

        if (typeSalle != null) {
            sql.append(" AND s.type_salle = ?");
        }

        sql.append(" GROUP BY s.id");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int idx = 1;
            ps.setString(idx++, date.getDayOfWeek().name().toUpperCase());
            ps.setTime(idx++, Time.valueOf(fin));
            ps.setTime(idx++, Time.valueOf(debut));
            ps.setTime(idx++, Time.valueOf(debut));
            ps.setTime(idx++, Time.valueOf(fin));
            ps.setTime(idx++, Time.valueOf(fin));
            ps.setTime(idx++, Time.valueOf(debut));
            ps.setDate(idx++, Date.valueOf(date));
            ps.setTime(idx++, Time.valueOf(fin));
            ps.setTime(idx++, Time.valueOf(debut));
            ps.setTime(idx++, Time.valueOf(debut));
            ps.setTime(idx++, Time.valueOf(fin));
            ps.setTime(idx++, Time.valueOf(fin));
            ps.setTime(idx++, Time.valueOf(debut));

            // Pour heure_fin_conflit
            ps.setString(idx++, date.getDayOfWeek().name().toUpperCase());
            ps.setTime(idx++, Time.valueOf(debut));
            ps.setDate(idx++, Date.valueOf(date));
            ps.setTime(idx++, Time.valueOf(debut));

            ps.setInt(idx++, capaciteMin);

            if (typeSalle != null) {
                ps.setString(idx++, typeSalle);
            }

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String equip = rs.getString("equipements");
                boolean hasAllEquip = equipRequis.isEmpty() ||
                        (equip != null && equipRequis.stream().allMatch(e -> equip.contains(e)));

                if (hasAllEquip) {
                    Salle sd = new Salle();
                    sd.setId(rs.getInt("id"));
                    sd.setNumero(rs.getString("numero"));
                    sd.setBatiment(rs.getString("batiment") != null ? rs.getString("batiment") : "—");
                    sd.setCapacite(rs.getInt("capacite"));
                    sd.setTypeSalle(rs.getString("type_salle"));
                    sd.setEquipements(equip != null ? equip : "Aucun");
                    sd.setStatut(rs.getString("statut"));

                    // Récupérer et formater l'heure de fin
                    String heureFin = rs.getString("heure_fin_conflit");
                    if ("Occupée".equals(sd.getStatut()) && heureFin != null) {
                        sd.setEquipements(sd.getEquipements() + " | Fin conflit: " + heureFin);
                    }

                    salles.add(sd);
                }
            }
        } catch (SQLException e) {
            System.err.println("[RechercheSalles] Erreur recherche : " + e.getMessage());
            new Alert(Alert.AlertType.ERROR, "Erreur lors de la recherche des salles : " + e.getMessage()).show();
        }

        return salles;
    }

    private void ouvrirFormulaireReservation(Salle salle) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Réserver " + salle.getNumero());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        TextField motifField = new TextField();
        motifField.setPromptText("Motif (ex: TD, réunion, étude...)");
        grid.add(new Label("Motif :"), 0, 0);
        grid.add(motifField, 1, 0);

        Spinner<Integer> dureeResa = new Spinner<>(30, 240, dureeSpinner.getValue(), 15);
        grid.add(new Label("Durée (min) :"), 0, 1);
        grid.add(dureeResa, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                enregistrerReservation(salle, motifField.getText(), dureeResa.getValue());
            }
            return null;
        });

        dialog.showAndWait();
    }

    private void enregistrerReservation(Salle salle, String motif, int duree) {
        LocalDate date = datePicker.getValue();
        LocalTime debut = LocalTime.parse(heureDebutCombo.getValue());
        // Calcul heure_fin depuis durée
        Int64Value.Builder dureeCombo = null;
        int dureeMinutes = Integer.parseInt(String.valueOf(dureeCombo.getValue()));
        LocalTime fin = debut.plusMinutes(dureeMinutes);

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO reservations_ponctuelles (utilisateur_id, salle_id, date_reservation, heure_debut, heure_fin, duree, motif, statut) " +
                             "VALUES (?, ?, ?, ?, ?, ?, ?, 'EN_ATTENTE')")) {

            ps.setInt(1, UserSession.getInstance().getUtilisateurConnecte().getId());
            ps.setInt(2, salle.getId());
            ps.setDate(3, Date.valueOf(date));
            ps.setTime(4, Time.valueOf(debut));
            ps.setTime(5, Time.valueOf(fin));
            ps.setInt(6, duree);
            ps.setString(7, motif.isEmpty() ? "Réservation rapide" : motif);

            ps.executeUpdate();
            new Alert(Alert.AlertType.INFORMATION, "Réservation envoyée avec succès ! (en attente de validation)").show();

        } catch (SQLException e) {
            System.err.println("[RechercheSalles] Erreur réservation : " + e.getMessage());
            new Alert(Alert.AlertType.ERROR, "Erreur lors de la réservation : " + e.getMessage()).show();
        }
    }
}