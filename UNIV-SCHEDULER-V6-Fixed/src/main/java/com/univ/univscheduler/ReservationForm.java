package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.UserSession;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ReservationForm extends Stage {

    private final Salle salle;
    private final ObservableList<Creneau> creneauxList = FXCollections.observableArrayList();

    public ReservationForm(Salle salle) {
        this.salle = salle;

        setTitle("Réserver " + salle.getNumero());
        initModality(Modality.APPLICATION_MODAL);
        setWidth(850);
        setHeight(880);
        centerOnScreen();

        VBox root = new VBox(25);
        root.setPadding(new Insets(40));
        root.setAlignment(Pos.TOP_CENTER);
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #f0f9ff, #e0f2fe); -fx-background-radius: 20;");

        Label titre = new Label("Réserver la salle " + salle.getNumero());
        titre.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");

        Label infoSalle = new Label("Capacité : " + salle.getCapacite() + " personnes • Type : " + salle.getTypeSalle());
        infoSalle.setStyle("-fx-font-size: 18px; -fx-text-fill: #64748b;");

        Separator sep1 = new Separator();

        Label lblCreneaux = new Label("Créneaux déjà réservés (validés)");
        lblCreneaux.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        TableView<Creneau> table = new TableView<>();
        table.setPlaceholder(new Label("Aucune réservation validée pour cette salle"));
        table.setPrefHeight(320);

        TableColumn<Creneau, String> colDebut = new TableColumn<>("Début");
        colDebut.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().dateDebut.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))));

        TableColumn<Creneau, String> colFin = new TableColumn<>("Fin");
        colFin.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().dateFin.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))));

        TableColumn<Creneau, String> colMotif = new TableColumn<>("Motif");
        colMotif.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().motif != null && !cell.getValue().motif.isBlank() ? cell.getValue().motif : "—"));

        TableColumn<Creneau, String> colCreePar = new TableColumn<>("Créé par");
        colCreePar.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().creePar));

        table.getColumns().addAll(colDebut, colFin, colMotif, colCreePar);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        chargerCreneaux(table);

        Separator sep2 = new Separator();

        GridPane grid = new GridPane();
        grid.setHgap(25);
        grid.setVgap(20);
        grid.setAlignment(Pos.CENTER);

        Label lblDate = new Label("Date");
        DatePicker dpDate = new DatePicker(LocalDate.now().plusDays(1));
        dpDate.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isBefore(LocalDate.now()));
            }
        });

        Label lblHeure = new Label("Heure début");
        Spinner<Integer> spHeure = new Spinner<>(0, 23, 8, 1);
        spHeure.setEditable(true);

        Label lblMinute = new Label("Minute début");
        Spinner<Integer> spMinute = new Spinner<>(0, 59, 0, 15);
        spMinute.setEditable(true);

        Label lblDuree = new Label("Durée (min)");
        Spinner<Integer> spDuree = new Spinner<>(15, 480, 90, 15);
        spDuree.setEditable(true);

        Label lblMotif = new Label("Motif");
        TextArea taMotif = new TextArea();
        taMotif.setPromptText("TD Java L2, réunion département, soutenance...");
        taMotif.setPrefRowCount(5);
        taMotif.setWrapText(true);

        grid.add(lblDate, 0, 0);
        grid.add(dpDate, 1, 0);
        grid.add(lblHeure, 0, 1);
        grid.add(spHeure, 1, 1);
        grid.add(lblMinute, 0, 2);
        grid.add(spMinute, 1, 2);
        grid.add(lblDuree, 0, 3);
        grid.add(spDuree, 1, 3);
        grid.add(lblMotif, 0, 4);
        grid.add(taMotif, 1, 4);

        ProgressIndicator loading = new ProgressIndicator();
        loading.setVisible(false);
        loading.setPrefSize(30, 30);

        Button btnValider = new Button("Valider la réservation");
        btnValider.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 18px; -fx-padding: 14 60; -fx-background-radius: 30;");

        btnValider.setOnAction(e -> {
            LocalDate date = dpDate.getValue();
            int heure = spHeure.getValue();
            int minute = spMinute.getValue();
            int duree = spDuree.getValue();
            String motif = taMotif.getText().trim();

            if (date == null || duree < 15) {
                showAlert(Alert.AlertType.WARNING, "Champs invalides", "Veuillez vérifier la date et la durée (minimum 15 min).");
                return;
            }

            if (motif.length() > 200) {
                showAlert(Alert.AlertType.WARNING, "Motif trop long", "Le motif ne doit pas dépasser 200 caractères.");
                return;
            }

            LocalDateTime debut = LocalDateTime.of(date, LocalTime.of(heure, minute));
            LocalDateTime fin = debut.plusMinutes(duree);

            // Bloquer si la réservation finit le lendemain (règle simple, modifiable)
            if (!fin.toLocalDate().equals(date)) {
                showAlert(Alert.AlertType.WARNING, "Créneau trop long", "La réservation ne doit pas dépasser minuit.");
                return;
            }

            loading.setVisible(true);
            btnValider.setDisable(true);

            // Vérification asynchrone du conflit
            new Thread(() -> {
                boolean conflit = ReservationUtils.aConflit(salle.getId(), debut, fin);

                javafx.application.Platform.runLater(() -> {
                    loading.setVisible(false);
                    btnValider.setDisable(false);

                    if (conflit) {
                        showAlert(Alert.AlertType.WARNING, "Conflit détecté", "La salle est déjà occupée ou a une réservation en attente sur ce créneau.");
                        return;
                    }

                    Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
                    if (user == null || user.getId() <= 0) {
                        showAlert(Alert.AlertType.ERROR, "Erreur de session", "Veuillez vous reconnecter.");
                        return;
                    }

                    try (Connection conn = DatabaseConnection.getConnection();
                         PreparedStatement ps = conn.prepareStatement(
                                 "INSERT INTO reservations_ponctuelles (utilisateur_id, salle_id, date_reservation, heure_debut, heure_fin, duree, motif, statut) " +
                                         "VALUES (?, ?, ?, ?, ?, ?, ?, 'EN_ATTENTE')")) {

                        ps.setInt(1, user.getId());
                        ps.setInt(2, salle.getId());
                        ps.setDate(3, Date.valueOf(date));
                        ps.setTime(4, Time.valueOf(debut.toLocalTime()));
                        ps.setTime(5, Time.valueOf(fin.toLocalTime()));
                        ps.setInt(6, duree);
                        ps.setString(7, motif.isBlank() ? "Réservation ponctuelle" : motif);

                        int rows = ps.executeUpdate();
                        if (rows > 0) {
                            // Notification à l'utilisateur
                            NotificationService.envoyer(user.getId(),
                                "📌 Réservation soumise",
                                "Votre demande de réservation pour " + salle.getNumero() + " le " +
                                date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) +
                                " à " + debut.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) +
                                " est en attente de validation.",
                                NotificationService.Type.INFO);
                            // Notification aux gestionnaires
                            NotificationService.envoyerARole("GESTIONNAIRE",
                                "⏳ Nouvelle demande de réservation",
                                user.getPrenom() + " " + user.getNom() + " demande " + salle.getNumero() +
                                " le " + date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) +
                                " à " + debut.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
                                NotificationService.Type.AVERTISSEMENT);
                            showAlert(Alert.AlertType.INFORMATION, "Succès", "Réservation enregistrée avec succès (en attente de validation).");
                            chargerCreneaux(table);
                            close();
                        } else {
                            showAlert(Alert.AlertType.ERROR, "Échec", "Aucune ligne insérée.");
                        }

                    } catch (SQLException ex) {
                        System.err.println("[ReservationForm] Erreur insertion : " + ex.getMessage());
                        showAlert(Alert.AlertType.ERROR, "Erreur base de données", ex.getMessage());
                    }
                });
            }).start();
        });

        Button btnAnnuler = new Button("Annuler");
        btnAnnuler.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-size: 16px; -fx-padding: 12 40; -fx-background-radius: 30;");
        btnAnnuler.setOnAction(e -> close());

        HBox boutons = new HBox(30, loading, btnValider, btnAnnuler);
        boutons.setAlignment(Pos.CENTER);

        root.getChildren().addAll(titre, infoSalle, sep1, lblCreneaux, table, sep2, grid, boutons);

        setScene(new Scene(root));
        show();
    }

    private void chargerCreneaux(TableView<Creneau> table) {
        creneauxList.clear();

        String sql = """
            SELECT r.date_reservation AS jour, r.heure_debut, r.duree, r.motif, r.statut, u.email AS cree_par
            FROM reservations_ponctuelles r
            JOIN utilisateurs u ON r.utilisateur_id = u.id
            WHERE r.salle_id = ?
              AND r.statut = 'VALIDEE'
            ORDER BY r.date_reservation DESC, r.heure_debut DESC
            LIMIT 50
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, salle.getId());
            ResultSet rs = ps.executeQuery();

            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

            while (rs.next()) {
                LocalDate jour = rs.getDate("jour").toLocalDate();
                LocalTime hDebut = rs.getTime("heure_debut").toLocalTime();
                int dureeMin = rs.getInt("duree");

                LocalDateTime debut = LocalDateTime.of(jour, hDebut);
                LocalDateTime fin = debut.plusMinutes(dureeMin);

                String motif = rs.getString("motif");
                String creePar = rs.getString("cree_par");

                Creneau c = new Creneau(debut, fin, motif, rs.getString("statut"), creePar);
                creneauxList.add(c);
            }

            table.setItems(creneauxList);

        } catch (SQLException e) {
            System.err.println("[ReservationForm] chargerCreneaux: " + e.getMessage());
            // Silently ignore - table will be empty
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private static class Creneau {
        LocalDateTime dateDebut, dateFin;
        String motif, statut, creePar;

        Creneau(LocalDateTime d, LocalDateTime f, String m, String s, String cp) {
            dateDebut = d;
            dateFin = f;
            motif = m;
            statut = s;
            creePar = cp;
        }
    }
}