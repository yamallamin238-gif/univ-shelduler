package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.animation.FadeTransition;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * ══════════════════════════════════════════════════════════
 *  MON EMPLOI DU TEMPS
 *  - Étudiant  → voit uniquement son groupe / sa classe
 *  - Enseignant → voit tous ses cours
 *  Support thème sombre / clair via ThemeManager
 * ══════════════════════════════════════════════════════════
 */
public class MonEmploiDuTempsPage {

    private final HelloApplication app;
    private static final String[] JOURS = {"LUNDI","MARDI","MERCREDI","JEUDI","VENDREDI","SAMEDI"};
    private static final String[] HEURES = {
            "07:00","08:00","09:00","10:00","11:00","12:00",
            "13:00","14:00","15:00","16:00","17:00","18:00","19:00"
    };

    public MonEmploiDuTempsPage(HelloApplication app) { this.app = app; }

    // ────────────────────────────────────────────────────────
    public VBox build() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null) return new VBox();

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color:" + Theme.BG + ";");

        // ── Topbar de la page ──
        HBox header = buildHeader(user);
        root.getChildren().add(header);

        // ── Bandeau identité étudiant ──
        if (user.isEtudiant()) {
            HBox identite = buildIdentiteBandeau(user);
            root.getChildren().add(identite);
        }

        // ── Zone principale ──
        VBox content = new VBox(20);
        content.setPadding(new Insets(24, 30, 30, 30));
        content.setStyle("-fx-background-color:" + Theme.BG + ";");
        VBox.setVgrow(content, Priority.ALWAYS);

        // Navigation semaine
        HBox[] semRef = { null };
        Runnable[] refreshRef = { null };

        DatePicker dpSemaine = new DatePicker(LocalDate.now());
        dpSemaine.setStyle(Theme.field() + " -fx-pref-width:160;");

        Label lblSemaine = new Label();
        lblSemaine.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");

        Button btnPrev = ghostBtn("‹  Précédente");
        Button btnNext = ghostBtn("Suivante  ›");
        Button btnAujourd = primarySmallBtn("Aujourd'hui");

        // Légende
        HBox legend = buildLegende();

        // Grille calendrier
        ScrollPane scrollCal = new ScrollPane();
        scrollCal.setStyle(Theme.scrollPane() + " -fx-background-color:" + Theme.BG + ";");
        scrollCal.setFitToWidth(true);
        VBox.setVgrow(scrollCal, Priority.ALWAYS);
        scrollCal.setPrefHeight(580);

        // Navigation
        HBox navBar = new HBox(10);
        navBar.setAlignment(Pos.CENTER_LEFT);
        navBar.setStyle(
                "-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:12; " +
                        "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:12; -fx-border-width:1; " +
                        "-fx-padding:12 18;"
        );
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        navBar.getChildren().addAll(btnPrev, dpSemaine, btnNext, btnAujourd, spacer, lblSemaine);

        // Actions de filtrage (pour enseignants/gestionnaires/admins)
        HBox filterBar = buildFilterBar(user);

        content.getChildren().addAll(navBar, legend, filterBar, scrollCal);
        root.getChildren().add(content);

        // Refresh
        final LocalDate[] currentMonday = { getMondayOf(LocalDate.now()) };
        Button btnExport = PDFExportService.buildExportButton(user, currentMonday,
            app != null && app.primaryStage != null ? app.primaryStage : null);
        navBar.getChildren().add(btnExport);
        Runnable[] refreshFn = { null };
        refreshFn[0] = () -> {
            LocalDate lundi = currentMonday[0];
            lblSemaine.setText("Semaine du " + lundi.format(
                    java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy", java.util.Locale.FRENCH)));
            // Charger les cours en arrière-plan pour ne pas bloquer l'UI
            new Thread(() -> {
                List<CoursItem> cours = chargerCours(user);
                javafx.application.Platform.runLater(() -> {
                    GridPane grid = buildCalendrier(user, lundi, filterBar, cours);
                    scrollCal.setContent(grid);
                });
            }, "edt-loader").start();
        };

        btnPrev.setOnAction(e -> { currentMonday[0] = currentMonday[0].minusWeeks(1); refreshFn[0].run(); });
        btnNext.setOnAction(e -> { currentMonday[0] = currentMonday[0].plusWeeks(1);  refreshFn[0].run(); });
        btnAujourd.setOnAction(e -> { currentMonday[0] = getMondayOf(LocalDate.now()); dpSemaine.setValue(LocalDate.now()); refreshFn[0].run(); });
        dpSemaine.setOnAction(e -> { currentMonday[0] = getMondayOf(dpSemaine.getValue()); refreshFn[0].run(); });

        refreshFn[0].run();

        // Animation
        root.setOpacity(0);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(280), root);
        fadeIn.setToValue(1); fadeIn.play();
        return root;
    }

    // ────────────────────────────────────────────────────────
    //  HEADER
    // ────────────────────────────────────────────────────────
    private HBox buildHeader(Utilisateur user) {
        HBox bar = new HBox(14);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 24, 0, 24));
        bar.setMinHeight(60);
        bar.setStyle(Theme.topbar());

        String icon  = user.isEtudiant() ? "🎓" : "👨‍🏫";
        String title = user.isEtudiant() ? "Mon Emploi du Temps" : "Mes Cours";

        Label ico = new Label(icon);
        ico.setStyle("-fx-font-size:22px;");
        Label ttl = new Label(title);
        ttl.setStyle(Theme.topbarTitle());
        HBox.setHgrow(ttl, Priority.ALWAYS);

        // Badge rôle
        String roleColor = user.isEtudiant() ? Theme.ACCENT2 : Theme.GREEN;
        String roleLabel = user.isEtudiant()
                ? "🎓 " + Theme.niveauLabel(user.getNiveau()) + " — " + safeGroupeNom(user)
                : "👨‍🏫 Enseignant";
        Label badgeRole = new Label(roleLabel);
        badgeRole.setStyle(
                "-fx-background-color:rgba(0,229,195,0.12); -fx-text-fill:" + roleColor + "; " +
                        "-fx-font-size:11px; -fx-font-weight:700; -fx-padding:5 14; " +
                        "-fx-background-radius:20; -fx-border-color:rgba(0,229,195,0.3); " +
                        "-fx-border-radius:20; -fx-border-width:1;"
        );

        bar.getChildren().addAll(ico, ttl, badgeRole);
        return bar;
    }

    // ────────────────────────────────────────────────────────
    //  BANDEAU IDENTITÉ ÉTUDIANT
    // ────────────────────────────────────────────────────────
    private HBox buildIdentiteBandeau(Utilisateur user) {
        HBox band = new HBox(20);
        band.setAlignment(Pos.CENTER_LEFT);
        band.setPadding(new Insets(14, 30, 14, 30));
        band.setStyle(
                "-fx-background-color:" + Theme.SURFACE2 + "; " +
                        "-fx-border-color:" + Theme.BORDER + "; -fx-border-width:0 0 1 0;"
        );

        // Avatar
        Label av = new Label(initials(user));
        av.setStyle(Theme.avatar() +
                " -fx-min-width:46; -fx-min-height:46; -fx-max-width:46; -fx-max-height:46;");

        // Infos
        VBox infos = new VBox(4);
        Label nomLabel = new Label(user.getNomComplet());
        nomLabel.setStyle("-fx-font-size:15px; -fx-font-weight:800; -fx-text-fill:" + Theme.TEXT + ";");

        HBox tags = new HBox(8);
        if (user.getNiveau() != null && !user.getNiveau().isBlank()) {
            Label lvl = badge(Theme.niveauLabel(user.getNiveau()), Theme.niveauColor(user.getNiveau()));
            tags.getChildren().add(lvl);
        }
        if (user.getGroupeNom() != null && !user.getGroupeNom().isBlank()) {
            Label grp = badge("📚 " + user.getGroupeNom(), Theme.ACCENT);
            tags.getChildren().add(grp);
        }
        if (user.getDepartement() != null && !user.getDepartement().isBlank()) {
            Label dep = badge("🏛️ " + user.getDepartement(), Theme.TEXT2);
            tags.getChildren().add(dep);
        }
        tags.getChildren().add(badge("🎓 Étudiant", Theme.ACCENT2));

        infos.getChildren().addAll(nomLabel, tags);
        band.getChildren().addAll(av, infos);
        return band;
    }

    // ────────────────────────────────────────────────────────
    //  FILTRE (pour enseignants/admins, invisible pour étudiants)
    // ────────────────────────────────────────────────────────
    private HBox buildFilterBar(Utilisateur user) {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        if (user.isEtudiant()) {
            // Étudiant : lecture seule, on affiche juste le groupe
            String infoText = "📋 Affichage de l'emploi du temps de votre classe";
            if (user.getGroupeNom() != null)
                infoText += " : " + user.getGroupeNom();
            Label info = new Label(infoText);
            info.setStyle(
                    "-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-style:italic; " +
                            "-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:8; " +
                            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:8; -fx-border-width:1; " +
                            "-fx-padding:8 14;"
            );
            bar.getChildren().add(info);
        }
        // Enseignant/Gestionnaire/Admin : barre de filtres vide (extensible)
        return bar;
    }

    // ────────────────────────────────────────────────────────
    //  LÉGENDE
    // ────────────────────────────────────────────────────────
    private HBox buildLegende() {
        HBox leg = new HBox(16);
        leg.setAlignment(Pos.CENTER_LEFT);
        leg.setPadding(new Insets(8, 0, 0, 0));
        String[][] items = {
                {"■", Theme.ACCENT,  "Cours Magistral (CM)"},
                {"■", Theme.ACCENT2, "Travaux Dirigés (TD)"},
                {"■", Theme.ACCENT3, "Travaux Pratiques (TP)"},
                {"■", Theme.RED,     "Examen"}
        };
        for (String[] it : items) {
            HBox row = new HBox(5); row.setAlignment(Pos.CENTER_LEFT);
            Label dot = new Label(it[0]); dot.setStyle("-fx-text-fill:" + it[1] + "; -fx-font-size:16px;");
            Label lbl = new Label(it[2]); lbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
            row.getChildren().addAll(dot, lbl);
            leg.getChildren().add(row);
        }
        return leg;
    }

    // ────────────────────────────────────────────────────────
    //  GRILLE CALENDRIER PRINCIPALE
    // ────────────────────────────────────────────────────────
    private GridPane buildCalendrier(Utilisateur user, LocalDate lundi, HBox filterBar, List<CoursItem> cours) {
        GridPane grid = new GridPane();
        grid.setHgap(1); grid.setVgap(1);
        grid.setStyle("-fx-background-color:" + Theme.BORDER + "; -fx-padding:1;");

        // En-tête heure (col 0)
        Label cornerLbl = new Label("🕐");
        cornerLbl.setMinSize(72, 48); cornerLbl.setAlignment(Pos.CENTER);
        cornerLbl.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-font-size:14px;");
        grid.add(cornerLbl, 0, 0);

        // En-têtes jours (col 1..6)
        String[] joursCourts = {"Lun","Mar","Mer","Jeu","Ven","Sam"};
        for (int j = 0; j < 6; j++) {
            LocalDate jour = lundi.plusDays(j);
            boolean isToday = jour.equals(LocalDate.now());
            String bg = isToday ? "rgba(61,126,255,0.18)" : Theme.SURFACE2;
            String tc = isToday ? Theme.ACCENT : Theme.TEXT;
            String txt = JOURS[j] + "\n" + jour.format(
                    java.time.format.DateTimeFormatter.ofPattern("dd/MM"));
            Label hdr = new Label(txt);
            hdr.setMinSize(170, 52); hdr.setAlignment(Pos.CENTER); hdr.setWrapText(true);
            hdr.setStyle(
                    "-fx-background-color:" + bg + "; -fx-font-size:11px; " +
                            "-fx-font-weight:800; -fx-text-fill:" + tc + "; -fx-alignment:center;"
            );
            grid.add(hdr, j + 1, 0);
        }

        // Lignes heures (row 1..N)
        for (int h = 0; h < HEURES.length; h++) {
            Label tl = new Label(HEURES[h]);
            tl.setMinSize(72, 56); tl.setAlignment(Pos.CENTER);
            tl.setStyle(
                    "-fx-background-color:" + Theme.SURFACE2 + "; -fx-font-size:11px; " +
                            "-fx-font-weight:700; -fx-text-fill:" + Theme.TEXT3 + "; -fx-alignment:center;"
            );
            grid.add(tl, 0, h + 1);
            for (int j = 0; j < 6; j++) {
                boolean isToday = lundi.plusDays(j).equals(LocalDate.now());
                VBox cell = new VBox(2);
                cell.setMinSize(170, 56);
                cell.setStyle("-fx-background-color:" + (isToday
                        ? "rgba(61,126,255,0.04)" : Theme.SURFACE) + ";");
                cell.setPadding(new Insets(2));
                grid.add(cell, j + 1, h + 1);
            }
        }

        // Placer les cours dans la grille (chargés en amont dans un thread séparé)
        for (CoursItem c : cours) {
            int jourIdx = Arrays.asList(JOURS).indexOf(c.jourSemaine);
            if (jourIdx < 0) continue;

            LocalTime debut = c.heureDebut;
            int heureRow = heureToRow(debut);
            if (heureRow < 0) continue;

            // Durée en slots (1 slot = 1h)
            int dureeMin = (int) java.time.Duration.between(debut, c.heureFin).toMinutes();
            int spans    = Math.max(1, (int) Math.ceil(dureeMin / 60.0));

            VBox eventBox = buildEventBox(c);
            eventBox.setMinSize(164, 50 * spans);
            eventBox.setPrefSize(164, 54 * spans);

            // Trouver la cellule et y ajouter l'event
            javafx.scene.Node cell = getCell(grid, jourIdx + 1, heureRow + 1);
            if (cell instanceof VBox vb) {
                vb.getChildren().add(eventBox);
                if (spans > 1) GridPane.setRowSpan(vb, spans);
            }
        }

        // Données démo si vide
        if (cours.isEmpty()) {
            placeDemoData(grid);
        }

        return grid;
    }

    // ────────────────────────────────────────────────────────
    //  BLOC D'UN COURS
    // ────────────────────────────────────────────────────────
    private VBox buildEventBox(CoursItem c) {
        VBox box = new VBox(3);
        box.setPadding(new Insets(6, 8, 6, 9));
        box.setStyle(Theme.getEventStyle(c.type));

        String tc = Theme.getEventTextColor(c.type);

        Label matLabel = new Label(c.matiere);
        matLabel.setStyle("-fx-font-size:11px; -fx-font-weight:800; -fx-text-fill:" + tc + ";");
        matLabel.setWrapText(true);

        Label profLabel = new Label("👤 " + c.prof);
        profLabel.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT2 + ";");

        Label salleLabel = new Label("📍 " + (c.salle != null ? c.salle : "—"));
        salleLabel.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");

        Label timeLabel = new Label(
                c.heureDebut.toString().substring(0,5) + " → " + c.heureFin.toString().substring(0,5));
        timeLabel.setStyle("-fx-font-size:9px; -fx-text-fill:" + Theme.TEXT3 + ";");

        // Badge type
        Label typeBadge = new Label(c.type);
        typeBadge.setStyle(
                "-fx-font-size:9px; -fx-font-weight:800; -fx-padding:1 6; " +
                        "-fx-background-color:rgba(0,0,0,0.08); -fx-background-radius:8; -fx-text-fill:" + tc + ";"
        );

        // Groupe (visible seulement pour les enseignants/admins)
        if (c.groupeNom != null && !c.groupeNom.isBlank()) {
            Label grpLabel = new Label("👥 " + c.groupeNom);
            grpLabel.setStyle("-fx-font-size:9px; -fx-text-fill:" + Theme.ACCENT + ";");
            box.getChildren().addAll(matLabel, profLabel, grpLabel, salleLabel, timeLabel);
        } else {
            box.getChildren().addAll(matLabel, profLabel, salleLabel, timeLabel);
        }

        box.setOnMouseEntered(e -> box.setStyle(Theme.getEventStyle(c.type) + " -fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),8,0,0,2);"));
        box.setOnMouseExited(e  -> box.setStyle(Theme.getEventStyle(c.type)));
        return box;
    }

    // ────────────────────────────────────────────────────────
    //  DONNÉES DEMO
    // ────────────────────────────────────────────────────────
    private void placeDemoData(GridPane grid) {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        String msg1, msg2;
        if (user != null && user.isEtudiant()) {
            msg1 = "📭 Aucun cours planifié pour votre groupe cette semaine.";
            msg2 = "Le gestionnaire n'a pas encore généré ou publié l'emploi du temps.\nRevenez plus tard ou contactez votre administration.";
        } else if (user != null && user.isEnseignant()) {
            msg1 = "📭 Aucun cours planifié pour vous cette semaine.";
            msg2 = "L'emploi du temps n'a pas encore été généré.\nContactez le gestionnaire si nécessaire.";
        } else {
            msg1 = "📭 Aucun cours planifié.";
            msg2 = "Utilisez l'onglet « Générer emploi du temps » pour créer le planning.";
        }
        VBox empty = new VBox(10);
        empty.setAlignment(Pos.CENTER);
        empty.setPadding(new Insets(40));
        Label ico  = new Label("📅");
        ico.setStyle("-fx-font-size:48px;");
        Label lbl1 = new Label(msg1);
        lbl1.setStyle("-fx-font-size:14px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + "; -fx-wrap-text:true; -fx-text-alignment:center;");
        lbl1.setWrapText(true);
        Label lbl2 = new Label(msg2);
        lbl2.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-wrap-text:true; -fx-text-alignment:center;");
        lbl2.setWrapText(true);
        empty.getChildren().addAll(ico, lbl1, lbl2);
        grid.add(empty, 1, 1, 6, 6);
    }

    // ────────────────────────────────────────────────────────
    //  CHARGEMENT BD
    // ────────────────────────────────────────────────────────
    private List<CoursItem> chargerCours(Utilisateur user) {
        List<CoursItem> list = new ArrayList<>();
        String sql;
        int paramId;

        if (user.isEtudiant()) {
            // [BUGFIX-V7] Priorité au groupeId déjà chargé au login (le plus fiable)
            // Fallback 1 : etudiants_groupe
            // Fallback 2 : niveau (dernier recours)
            if (user.getGroupeId() > 0) {
                // CAS NOMINAL : on a le groupe_id directement → requête simple et fiable
                sql = """
                    SELECT m.nom AS matiere,
                           CONCAT(u.prenom,' ',u.nom) AS prof,
                           s.numero AS salle,
                           c.type_cours,
                           cr.jour_semaine,
                           cr.heure_debut,
                           cr.heure_fin,
                           g.nom AS groupe_nom,
                           g.niveau
                    FROM cours c
                    JOIN matieres m      ON c.matiere_id    = m.id
                    JOIN utilisateurs u ON c.enseignant_id = u.id
                    JOIN groupes g       ON c.groupe_id     = g.id
                    JOIN creneaux cr    ON c.creneau_id    = cr.id
                    LEFT JOIN salles s  ON c.salle_id      = s.id
                    WHERE c.actif = 1 AND c.publie = 1
                    AND c.groupe_id = ?
                    ORDER BY cr.jour_semaine, cr.heure_debut
                    """;
                paramId = user.getGroupeId();
            } else {
                // FALLBACK : pas de groupe_id → chercher via etudiants_groupe puis niveau
                sql = """
                    SELECT m.nom AS matiere,
                           CONCAT(u.prenom,' ',u.nom) AS prof,
                           s.numero AS salle,
                           c.type_cours,
                           cr.jour_semaine,
                           cr.heure_debut,
                           cr.heure_fin,
                           g.nom AS groupe_nom,
                           g.niveau
                    FROM cours c
                    JOIN matieres m      ON c.matiere_id    = m.id
                    JOIN utilisateurs u ON c.enseignant_id = u.id
                    JOIN groupes g       ON c.groupe_id     = g.id
                    JOIN creneaux cr    ON c.creneau_id    = cr.id
                    LEFT JOIN salles s  ON c.salle_id      = s.id
                    WHERE c.actif = 1 AND c.publie = 1
                    AND (
                        c.groupe_id IN (
                            SELECT eg.groupe_id FROM etudiants_groupe eg WHERE eg.etudiant_id = ?
                        )
                        OR (
                            c.groupe_id IN (
                                SELECT g2.id FROM groupes g2
                                WHERE g2.niveau = (SELECT niveau FROM utilisateurs WHERE id = ?)
                            )
                        )
                    )
                    ORDER BY cr.jour_semaine, cr.heure_debut
                    """;
                paramId = user.getId();
            }
        } else if (user.isEnseignant()) {
            sql = """
                SELECT m.nom AS matiere,
                       CONCAT(u.prenom,' ',u.nom) AS prof,
                       s.numero AS salle,
                       c.type_cours,
                       cr.jour_semaine,
                       cr.heure_debut,
                       cr.heure_fin,
                       g.nom AS groupe_nom,
                       g.niveau
                FROM cours c
                JOIN matieres m      ON c.matiere_id    = m.id
                JOIN utilisateurs u ON c.enseignant_id = u.id
                JOIN groupes g       ON c.groupe_id     = g.id
                JOIN creneaux cr    ON c.creneau_id    = cr.id
                LEFT JOIN salles s  ON c.salle_id      = s.id
                WHERE c.enseignant_id = ?
                AND c.actif = 1 AND c.publie = 1
                ORDER BY cr.jour_semaine, cr.heure_debut
                """;
            paramId = user.getId();
        } else {
            // Gestionnaire / Admin : tous les cours
            sql = """
                SELECT m.nom AS matiere,
                       CONCAT(u.prenom,' ',u.nom) AS prof,
                       s.numero AS salle,
                       c.type_cours,
                       cr.jour_semaine,
                       cr.heure_debut,
                       cr.heure_fin,
                       g.nom AS groupe_nom,
                       g.niveau
                FROM cours c
                JOIN matieres m      ON c.matiere_id    = m.id
                JOIN utilisateurs u ON c.enseignant_id = u.id
                JOIN groupes g       ON c.groupe_id     = g.id
                JOIN creneaux cr    ON c.creneau_id    = cr.id
                LEFT JOIN salles s  ON c.salle_id      = s.id
                WHERE c.actif = 1 AND c.publie = 1
                ORDER BY cr.jour_semaine, cr.heure_debut
                """;
            paramId = -1;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            PreparedStatement ps;
            if (user.isEtudiant()) {
                ps = conn.prepareStatement(sql);
                if (user.getGroupeId() > 0) {
                    // Requête simple avec 1 paramètre (groupe_id)
                    ps.setInt(1, user.getGroupeId());
                } else {
                    // Requête fallback avec 2 paramètres (etudiant_id x2)
                    ps.setInt(1, user.getId());
                    ps.setInt(2, user.getId());
                }
            } else if (paramId >= 0) {
                ps = conn.prepareStatement(sql);
                ps.setInt(1, paramId);
            } else {
                ps = conn.prepareStatement(sql);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                CoursItem item = new CoursItem(
                        rs.getString("matiere"),
                        rs.getString("prof"),
                        rs.getString("salle"),
                        rs.getString("type_cours"),
                        rs.getString("jour_semaine"),
                        rs.getTime("heure_debut").toLocalTime(),
                        rs.getTime("heure_fin").toLocalTime(),
                        rs.getString("groupe_nom")
                );
                list.add(item);
            }
            // Enrichir l'utilisateur étudiant avec son niveau/groupe si on les a pas encore
            if (user.isEtudiant() && !list.isEmpty() && user.getNiveau() == null) {
                user.setNiveau(list.get(0).niveau);
                user.setGroupeNom(list.get(0).groupeNom);
            }
        } catch (Exception e) {
            System.err.println("[MonEmploiDuTemps] BD non disponible — données démo affichées. " + e.getMessage());
        }
        return list;
    }

    // ────────────────────────────────────────────────────────
    //  UTILITAIRES
    // ────────────────────────────────────────────────────────
    private LocalDate getMondayOf(LocalDate d) {
        if (d == null) d = LocalDate.now();
        while (d.getDayOfWeek() != java.time.DayOfWeek.MONDAY) d = d.minusDays(1);
        return d;
    }

    private int heureToRow(LocalTime t) {
        for (int i = 0; i < HEURES.length; i++) {
            if (LocalTime.parse(HEURES[i]).getHour() == t.getHour()) return i;
        }
        return -1;
    }

    private javafx.scene.Node getCell(GridPane g, int col, int row) {
        for (javafx.scene.Node n : g.getChildren()) {
            Integer c = GridPane.getColumnIndex(n);
            Integer r = GridPane.getRowIndex(n);
            if (c != null && r != null && c == col && r == row) return n;
        }
        return null;
    }

    private String initials(Utilisateur u) {
        String p = u.getPrenom() != null && !u.getPrenom().isBlank() ? u.getPrenom().substring(0,1) : "";
        String n = u.getNom()    != null && !u.getNom().isBlank()    ? u.getNom().substring(0,1)    : "";
        return (p + n).toUpperCase();
    }

    private String safeGroupeNom(Utilisateur u) {
        return u.getGroupeNom() != null ? u.getGroupeNom() : "—";
    }

    private Label badge(String text, String color) {
        Label l = new Label(text);
        l.setStyle(
                "-fx-background-color:rgba(61,126,255,0.1); -fx-text-fill:" + color + "; " +
                        "-fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 10; -fx-background-radius:12; " +
                        "-fx-border-color:rgba(61,126,255,0.2); -fx-border-radius:12; -fx-border-width:1;"
        );
        return l;
    }

    private Button ghostBtn(String text) {
        Button b = new Button(text);
        b.setStyle(Theme.btnGhost());
        b.setOnMouseEntered(e -> b.setStyle(Theme.btnGhostHover()));
        b.setOnMouseExited(e  -> b.setStyle(Theme.btnGhost()));
        return b;
    }

    private Button primarySmallBtn(String text) {
        Button b = new Button(text);
        String sn = "-fx-background-color:rgba(61,126,255,0.15); -fx-text-fill:" + Theme.ACCENT + "; " +
                "-fx-font-size:12px; -fx-font-weight:700; -fx-padding:7 14; -fx-background-radius:9; " +
                "-fx-cursor:hand; -fx-border-color:rgba(61,126,255,0.3); -fx-border-radius:9; -fx-border-width:1;";
        b.setStyle(sn);
        b.setOnMouseEntered(e -> b.setStyle(Theme.btnPrimary() + " -fx-padding:7 14; -fx-font-size:12px;"));
        b.setOnMouseExited(e  -> b.setStyle(sn));
        return b;
    }

    // ────────────────────────────────────────────────────────
    //  MODÈLE INTERNE
    // ────────────────────────────────────────────────────────
    private static class CoursItem {
        final String    matiere, prof, salle, type, jourSemaine, groupeNom;
        final LocalTime heureDebut, heureFin;
        String niveau;

        CoursItem(String matiere, String prof, String salle, String type,
                  String jourSemaine, LocalTime debut, LocalTime fin, String groupeNom) {
            this.matiere = matiere; this.prof = prof; this.salle = salle;
            this.type = type != null ? type : "CM";
            this.jourSemaine = jourSemaine != null ? jourSemaine.toUpperCase() : "LUNDI";
            this.heureDebut  = debut; this.heureFin = fin;
            this.groupeNom   = groupeNom;
        }
    }
}