package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.*;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class EmploiDuTempsPage {
    private final Utilisateur user;
    private final HelloApplication app;

    // Grille : clé = "jour(1-5)-heure(0-10)", valeur = EventEntry
    private final Map<String, EventEntry> eventsCache = new HashMap<>();

    public EmploiDuTempsPage(Utilisateur user, HelloApplication app) {
        this.user = user; this.app = app;
    }

    public Pane build() {
        VBox root = new VBox(20);
        root.setPadding(new Insets(30, 36, 36, 36));
        root.setStyle("-fx-background-color: " + Theme.BG + ";");

        // Header
        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        VBox hLeft = new VBox(3);
        String titleText = "ETUDIANT".equals(user.getRole()) || "ENSEIGNANT".equals(user.getRole())
            ? "📅 Mon Emploi du Temps" : "📅 Emplois du Temps";
        Label title = new Label(titleText);
        title.setStyle(Theme.title(20));
        Label sub = new Label("Semaine du " + mondayOfWeek(LocalDate.now()));
        sub.setStyle(Theme.subtitle());
        hLeft.getChildren().addAll(title, sub);
        HBox.setHgrow(hLeft, Priority.ALWAYS);

        HBox btnRow = new HBox(10);
        if ("GESTIONNAIRE".equals(user.getRole()) || "ADMIN".equals(user.getRole())) {
            Button addBtn = new Button("+ Ajouter cours");
            addBtn.setStyle(Theme.btnPrimary());
            Theme.applyHover(addBtn, Theme.btnPrimary(), Theme.btnPrimaryHover());
            addBtn.setOnAction(e -> new GestionEmploiDuTempsPage().show());
            btnRow.getChildren().add(addBtn);
        }
        header.getChildren().addAll(hLeft, btnRow);

        // Filtres chargés depuis la BD
        HBox filters = new HBox(12);
        filters.setAlignment(Pos.CENTER_LEFT);

        // Conteneur pour la grille (sera rafraîchi)
        VBox gridCard = new VBox(0);
        gridCard.setStyle(Theme.card());

        if ("ETUDIANT".equals(user.getRole()) || "ENSEIGNANT".equals(user.getRole())) {
            // Filtre semaine uniquement
            filters.getChildren().add(new Label("Semaine :") {{ setStyle(Theme.label()); }});
            DatePicker dp = new DatePicker(LocalDate.now());
            dp.setStyle(Theme.field());
            filters.getChildren().add(dp);

            // Charger la grille pour la semaine courante
            refreshGrid(gridCard, dp.getValue(), null, null);

            dp.valueProperty().addListener((obs, o, nv) -> {
                sub.setText("Semaine du " + mondayOfWeek(nv != null ? nv : LocalDate.now()));
                refreshGrid(gridCard, nv != null ? nv : LocalDate.now(), null, null);
            });
        } else {
            // Filtres Groupe + Enseignant chargés depuis la BD
            ComboBox<String> groupeFilter = new ComboBox<>();
            groupeFilter.setValue("Tous les groupes");
            groupeFilter.setStyle(Theme.field());

            ComboBox<String> profFilter = new ComboBox<>();
            profFilter.setValue("Tous les enseignants");
            profFilter.setStyle(Theme.field());

            DatePicker dpGest = new DatePicker(LocalDate.now());
            dpGest.setStyle(Theme.field());

            filters.getChildren().add(new Label("Semaine :") {{ setStyle(Theme.label()); }});
            filters.getChildren().addAll(dpGest, groupeFilter, profFilter);

            // Charger groupes depuis BD
            new Thread(() -> {
                List<String> groupes = new ArrayList<>();
                groupes.add("Tous les groupes");
                try (Connection cn = DatabaseConnection.getConnection();
                     ResultSet rs = cn.createStatement().executeQuery(
                             "SELECT nom FROM groupes ORDER BY nom")) {
                    while (rs.next()) groupes.add(rs.getString("nom"));
                } catch (Exception ignored) {}
                Platform.runLater(() -> {
                    groupeFilter.getItems().setAll(groupes);
                    groupeFilter.setValue("Tous les groupes");
                });
            }).start();

            // Charger enseignants depuis BD
            new Thread(() -> {
                List<String> profs = new ArrayList<>();
                profs.add("Tous les enseignants");
                try (Connection cn = DatabaseConnection.getConnection();
                     ResultSet rs = cn.createStatement().executeQuery(
                             "SELECT CONCAT(prenom,' ',nom) AS nom FROM utilisateurs WHERE role='ENSEIGNANT' AND actif=1 ORDER BY nom")) {
                    while (rs.next()) profs.add(rs.getString("nom"));
                } catch (Exception ignored) {}
                Platform.runLater(() -> {
                    profFilter.getItems().setAll(profs);
                    profFilter.setValue("Tous les enseignants");
                });
            }).start();

            // Charger grille initiale
            refreshGrid(gridCard, LocalDate.now(), null, null);

            // Listener rafraîchissement
            dpGest.valueProperty().addListener((obs, o, nv) ->
                refreshGrid(gridCard, nv != null ? nv : LocalDate.now(),
                    "Tous les groupes".equals(groupeFilter.getValue()) ? null : groupeFilter.getValue(),
                    "Tous les enseignants".equals(profFilter.getValue()) ? null : profFilter.getValue()));
            groupeFilter.valueProperty().addListener((obs, o, nv) ->
                refreshGrid(gridCard, dpGest.getValue() != null ? dpGest.getValue() : LocalDate.now(),
                    "Tous les groupes".equals(nv) ? null : nv,
                    "Tous les enseignants".equals(profFilter.getValue()) ? null : profFilter.getValue()));
            profFilter.valueProperty().addListener((obs, o, nv) ->
                refreshGrid(gridCard, dpGest.getValue() != null ? dpGest.getValue() : LocalDate.now(),
                    "Tous les groupes".equals(groupeFilter.getValue()) ? null : groupeFilter.getValue(),
                    "Tous les enseignants".equals(nv) ? null : nv));
        }

        // Légende
        HBox legend = new HBox(16);
        legend.setPadding(new Insets(10, 0, 0, 0));
        legend.setAlignment(Pos.CENTER_LEFT);
        legend.getChildren().addAll(
            legendItem("■", Theme.ACCENT, "CM – Cours magistral"),
            legendItem("■", Theme.ACCENT2, "TD – Travaux Dirigés"),
            legendItem("■", Theme.ACCENT3, "TP – Travaux Pratiques"),
            legendItem("■", Theme.RED, "EXAM – Examen")
        );

        root.getChildren().addAll(header, filters, gridCard, legend);
        return root;
    }

    // ══════════════════════════════════════════════════════
    //  Chargement BD + construction de la grille
    // ══════════════════════════════════════════════════════

    private void refreshGrid(VBox gridCard, LocalDate refDate,
                              String groupeFilter, String profFilter) {
        new Thread(() -> {
            Map<String, EventEntry> events = loadEventsFromDB(refDate, groupeFilter, profFilter);
            Platform.runLater(() -> {
                eventsCache.clear();
                eventsCache.putAll(events);
                ScrollPane scroll = new ScrollPane(buildScheduleGrid(refDate));
                scroll.setStyle(Theme.scrollPane());
                scroll.setFitToWidth(true);
                gridCard.getChildren().setAll(scroll);
            });
        }).start();
    }

    /**
     * Requête principale sur la table cours/créneaux.
     * Adapte selon le schéma réel de votre BD.
     * Clé de retour : "jour(1=lun..5=ven)-heure(0=08h00..10=18h00)"
     */
    private Map<String, EventEntry> loadEventsFromDB(LocalDate refDate,
                                                      String groupeFilter, String profFilter) {
        Map<String, EventEntry> map = new HashMap<>();
        LocalDate monday = refDate.minusDays(refDate.getDayOfWeek().getValue() - 1);
        LocalDate friday = monday.plusDays(4);

        try (Connection conn = DatabaseConnection.getConnection()) {
            // ── Requête principale : cours publiés, jointure correcte cours→creneaux ──
            // [BUGFIX-V6] cr.cours_id n'existe pas → bon sens : cours.creneau_id
            // [BUGFIX-V6] Filtre publie=1 : seuls les EDT publiés par le gestionnaire sont visibles
            // Les creneaux stockent jour_semaine (LUNDI…VENDREDI) + heure_debut TIME
            StringBuilder sb = new StringBuilder(
                "SELECT " +
                "  cr.jour_semaine AS jour_nom, " +
                "  HOUR(cr.heure_debut) AS h_debut, " +
                "  HOUR(cr.heure_fin)   AS h_fin, " +
                "  m.nom AS matiere, " +
                "  CONCAT(u.prenom,' ',u.nom) AS prof, " +
                "  s.numero AS salle, " +
                "  c.type_cours AS type " +
                "FROM cours c " +
                "JOIN creneaux cr ON c.creneau_id = cr.id " +
                "JOIN matieres m  ON c.matiere_id = m.id " +
                "LEFT JOIN salles s ON c.salle_id = s.id " +
                "JOIN groupes g   ON c.groupe_id = g.id " +
                "JOIN utilisateurs u ON c.enseignant_id = u.id " +
                "WHERE c.actif = 1 AND c.publie = 1 "
            );
            List<Object> params = new ArrayList<>();

            // Filtre rôle utilisateur
            if ("ETUDIANT".equals(user.getRole()) && user.getGroupeId() > 0) {
                sb.append("AND c.groupe_id = ? ");
                params.add(user.getGroupeId());
            } else if ("ENSEIGNANT".equals(user.getRole())) {
                sb.append("AND c.enseignant_id = ? ");
                params.add(user.getId());
            }
            // Filtres gestionnaire
            if (groupeFilter != null) {
                sb.append("AND g.nom = ? ");
                params.add(groupeFilter);
            }
            if (profFilter != null) {
                sb.append("AND CONCAT(u.prenom,' ',u.nom) = ? ");
                params.add(profFilter);
            }

            try (PreparedStatement ps = conn.prepareStatement(sb.toString())) {
                for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        // Convertir jour_semaine (LUNDI..VENDREDI) → index 1..5
                        String jourNom = rs.getString("jour_nom");
                        int jour = switch (jourNom != null ? jourNom.toUpperCase() : "") {
                            case "LUNDI"    -> 1;
                            case "MARDI"    -> 2;
                            case "MERCREDI" -> 3;
                            case "JEUDI"    -> 4;
                            case "VENDREDI" -> 5;
                            default -> -1;
                        };
                        if (jour < 1) continue;
                        int heureBrute = rs.getInt("h_debut"); // 8..18
                        int hIdx = heureBrute - 8; // 0..10
                        if (hIdx < 0 || hIdx > 10) continue;
                        int hFin  = rs.getInt("h_fin");
                        int duree = Math.max(1, hFin - heureBrute);
                        String matiere = rs.getString("matiere");
                        String prof    = rs.getString("prof");
                        String salle   = rs.getString("salle");
                        String type    = rs.getString("type");
                        String label   = matiere + (prof != null ? "\n" + prof : "");
                        map.put(jour + "-" + hIdx, new EventEntry(label, salle, type, duree));
                    }
                }
            }
        } catch (SQLException e) {
            // Table creneaux absente : essai avec reservations_ponctuelles
            System.err.println("[EmploiDuTempsPage] creneaux: " + e.getMessage() + " — essai reservations_ponctuelles");
            try (Connection conn2 = DatabaseConnection.getConnection()) {
                String sql2 =
                    "SELECT DAYOFWEEK(rp.date_reservation) AS dow, " +
                    "  HOUR(rp.heure_debut) AS h_debut, " +
                    "  CEIL(rp.duree/60.0) AS duree_h, " +
                    "  rp.motif AS matiere, " +
                    "  s.numero AS salle, " +
                    "  rp.type_evenement AS type " +
                    "FROM reservations_ponctuelles rp " +
                    "JOIN salles s ON rp.salle_id = s.id " +
                    "WHERE rp.statut = 'VALIDEE' " +
                    "  AND rp.date_reservation BETWEEN ? AND ?";
                try (PreparedStatement ps2 = conn2.prepareStatement(sql2)) {
                    ps2.setDate(1, Date.valueOf(monday));
                    ps2.setDate(2, Date.valueOf(friday));
                    try (ResultSet rs2 = ps2.executeQuery()) {
                        while (rs2.next()) {
                            int dow = rs2.getInt("dow");
                            int jour = (dow >= 2 && dow <= 6) ? dow - 1 : -1;
                            if (jour < 0) continue;
                            int hIdx = rs2.getInt("h_debut") - 8;
                            if (hIdx < 0 || hIdx > 10) continue;
                            int duree = Math.max(1, rs2.getInt("duree_h"));
                            map.put(jour + "-" + hIdx, new EventEntry(
                                rs2.getString("matiere"), rs2.getString("salle"),
                                rs2.getString("type") != null ? rs2.getString("type") : "CM", duree));
                        }
                    }
                }
            } catch (SQLException e2) {
                System.err.println("[EmploiDuTempsPage] reservations_ponctuelles: " + e2.getMessage());
                // BD inaccessible — grille vide (pas de données fictives)
            }
        }
        return map;
    }

    // ══════════════════════════════════════════════════════
    //  Construction visuelle de la grille
    // ══════════════════════════════════════════════════════

    private GridPane buildScheduleGrid(LocalDate refDate) {
        GridPane grid = new GridPane();
        grid.setHgap(1); grid.setVgap(1);
        grid.setStyle("-fx-background-color: " + Theme.BORDER + "; -fx-padding: 1;");

        LocalDate monday = refDate.minusDays(refDate.getDayOfWeek().getValue() - 1);
        String[] jourLabels = new String[6];
        jourLabels[0] = "";
        String[] nomJours = {"LUNDI","MARDI","MERCREDI","JEUDI","VENDREDI"};
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd");
        for (int j = 0; j < 5; j++)
            jourLabels[j + 1] = nomJours[j] + " " + monday.plusDays(j).format(fmt);

        String[] heures = {"08:00","09:00","10:00","11:00","12:00","13:00","14:00","15:00","16:00","17:00","18:00"};

        // En-têtes jours
        for (int j = 0; j < jourLabels.length; j++) {
            Label hdr = new Label(jourLabels[j]);
            hdr.setMinWidth(j == 0 ? 60 : 160);
            hdr.setAlignment(Pos.CENTER);
            hdr.setPadding(new Insets(10));
            hdr.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-font-size:11px; -fx-font-weight:800; " +
                "-fx-text-fill:" + (j == 0 ? Theme.TEXT3 : Theme.TEXT) + "; -fx-alignment:center;");
            grid.add(hdr, j, 0);
        }

        // Lignes heures
        for (int h = 0; h < heures.length; h++) {
            Label tl = new Label(heures[h]);
            tl.setMinWidth(60); tl.setMinHeight(54);
            tl.setAlignment(Pos.CENTER);
            tl.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-font-size:11px; -fx-font-weight:700; " +
                "-fx-text-fill:" + Theme.TEXT3 + "; -fx-alignment:center;");
            grid.add(tl, 0, h + 1);

            for (int j = 1; j <= 5; j++) {
                VBox cell = new VBox(0);
                cell.setMinHeight(54); cell.setMinWidth(160);
                cell.setStyle("-fx-background-color:" + Theme.SURFACE + ";");
                EventEntry ev = eventsCache.get(j + "-" + h);
                if (ev != null) {
                    Label evLabel = new Label(ev.matiere + "\n" + ev.salle);
                    evLabel.setWrapText(true);
                    evLabel.setStyle(Theme.getEventStyle(ev.type) +
                        " -fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + Theme.getEventTextColor(ev.type) + ";" +
                        " -fx-min-height:" + (ev.duree * 54) + "; -fx-min-width:155; -fx-max-width:155;");
                    cell.getChildren().add(evLabel);
                }
                grid.add(cell, j, h + 1);
            }
        }
        return grid;
    }

    private HBox legendItem(String dot, String color, String label) {
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        Label d = new Label(dot);
        d.setStyle("-fx-text-fill:" + color + "; -fx-font-size:14px;");
        Label l = new Label(label);
        l.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        row.getChildren().addAll(d, l);
        return row;
    }

    private String mondayOfWeek(LocalDate ref) {
        LocalDate mon = ref.minusDays(ref.getDayOfWeek().getValue() - 1);
        return mon.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", java.util.Locale.FRENCH));
    }

    record EventEntry(String matiere, String salle, String type, int duree) {}
}
