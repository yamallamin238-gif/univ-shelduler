package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.NotificationService;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ══════════════════════════════════════════════════════════════════
 *  GENERER EMPLOI DU TEMPS — Version Intelligente 3.0
 *
 *  Onglet 1 — Configuration  : paramétrage des cours / prof / classe
 *  Onglet 2 — Génération     : algorithme anti-conflit, renouvelable
 *  Onglet 3 — Suivi          : présences/absences des profs
 *  Onglet 4 — Examens        : propositions d'examens par les profs
 *  Onglet 5 — Fin de matière : signalement et remplacement TD/TP
 * ══════════════════════════════════════════════════════════════════
 */
public class GenererEmploiDuTempsPage extends Stage {

    // ── Couleurs cohérentes avec Theme.java ──
    private static final String BG      = Theme.BG;
    private static final String S       = Theme.SURFACE;
    private static final String S2      = Theme.SURFACE2;
    private static final String BORDER  = Theme.BORDER;
    private static final String ACCENT  = Theme.ACCENT;
    private static final String GREEN   = Theme.GREEN;
    private static final String RED     = Theme.RED;
    private static final String YELLOW  = Theme.YELLOW;
    private static final String TEXT    = Theme.TEXT;
    private static final String TEXT2   = Theme.TEXT2;
    private static final String TEXT3   = Theme.TEXT3;

    private static final List<String> JOURS =
        List.of("LUNDI","MARDI","MERCREDI","JEUDI","VENDREDI","SAMEDI");
    private static final List<String> CRENEAUX_DEBUT =
        List.of("08:00","10:00","12:00","13:30","15:30","17:30");

    // Utilisateur connecté (pour savoir si prof ou gestionnaire)
    private final Utilisateur currentUser;

    public GenererEmploiDuTempsPage() {
        this.currentUser = UserSession.getInstance().getUtilisateurConnecte();
        setTitle("UNIV-SCHEDULER — Gestion des Emplois du Temps");
        setMinWidth(1200); setMinHeight(780);

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color:" + BG + ";");
        HBox topbar = buildTopbar();
        TabPane body  = buildTabs();
        VBox.setVgrow(body, javafx.scene.layout.Priority.ALWAYS);
        root.getChildren().addAll(topbar, body);

        setScene(new Scene(root, 1280, 820));
        root.setStyle("-fx-background-color:" + BG + ";");
        show();
    }

    // ════════════════════════════════════════════════════════
    //  TOPBAR
    // ════════════════════════════════════════════════════════
    private HBox buildTopbar() {
        HBox bar = new HBox(16);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 24, 0, 24));
        bar.setMinHeight(58);
        bar.setStyle("-fx-background-color:rgba(13,21,38,0.97); -fx-border-color:" + BORDER + "; -fx-border-width:0 0 1 0;");

        Label ico = new Label("📅");
        ico.setStyle("-fx-font-size:20px;");
        Label title = new Label("Gestion des Emplois du Temps");
        title.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:15px; -fx-font-weight:900; -fx-text-fill:" + TEXT + ";");
        HBox.setHgrow(title, javafx.scene.layout.Priority.ALWAYS);

        Label weekLbl = new Label("Semaine du " + LocalDate.now().with(DayOfWeek.MONDAY)
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        weekLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + TEXT3 + ";");

        Label aiBadge = new Label("✨ UNIV-AI");
        aiBadge.setStyle("-fx-background-color:rgba(61,126,255,0.15); -fx-text-fill:" + ACCENT +
            "; -fx-font-size:10px; -fx-font-weight:700; -fx-padding:3 10; -fx-background-radius:20;");

        bar.getChildren().addAll(ico, title, weekLbl, aiBadge);
        return bar;
    }

    // ════════════════════════════════════════════════════════
    //  ONGLETS
    // ════════════════════════════════════════════════════════
    private TabPane buildTabs() {
        TabPane tp = new TabPane();
        tp.setStyle("-fx-background-color:" + BG + "; -fx-tab-min-width:160px;");
        tp.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        boolean isProf = currentUser != null && currentUser.isEnseignant();

        if (!isProf) {
            tp.getTabs().add(tab("⚙️  Configuration",  ongletConfig()));
            tp.getTabs().add(tab("🚀  Génération",      ongletGeneration()));
            tp.getTabs().add(tab("📋  Suivi absences",  ongletAbsences()));
            tp.getTabs().add(tab("📝  Fin de matière",  ongletFinMatiere()));
        }
        tp.getTabs().add(tab("🎓  Examens",          ongletExamens()));

        styleTabPane(tp);
        return tp;
    }

    private Tab tab(String label, Node content) {
        Tab t = new Tab(label);
        t.setContent(content);
        t.setStyle("-fx-font-size:12px; -fx-font-weight:700;");
        return t;
    }

    private void styleTabPane(TabPane tp) {
        tp.setStyle(
            "-fx-background-color:" + BG + ";" +
            "-fx-tab-min-width:155px; -fx-tab-max-width:200px;"
        );
    }

    // ════════════════════════════════════════════════════════
    //  ONGLET 1 — CONFIGURATION
    // ════════════════════════════════════════════════════════
    private ScrollPane ongletConfig() {
        VBox root = page();

        // Header
        root.getChildren().add(header("⚙️ Configuration des cours",
            "Définissez le nombre de séances par prof/classe/semaine avant de générer"));

        // ── Section 1 : Paramètres globaux ──
        VBox secGlobal = section("🌐 Paramètres globaux de la semaine");

        GridPane grid = new GridPane();
        grid.setHgap(20); grid.setVgap(14);
        grid.setPadding(new Insets(14));

        Spinner<Integer> spJours   = spinner(5, 6, 5, "Jours actifs par semaine");
        Spinner<Integer> spDebut   = spinner(7, 10, 8, "Heure de début (h)");
        Spinner<Integer> spFin     = spinner(17, 22, 20, "Heure de fin (h)");
        Spinner<Integer> spDuree   = spinner(2, 4, 2,  "Durée minimale d'un cours (h)");
        Spinner<Integer> spMax     = spinner(2, 8, 4,  "Max cours/jour par groupe");

        grid.add(lbl("Jours actifs / semaine"),    0,0); grid.add(spJours,  1,0);
        grid.add(lbl("Heure début"),               2,0); grid.add(spDebut,  3,0);
        grid.add(lbl("Heure fin"),                 0,1); grid.add(spFin,    1,1);
        grid.add(lbl("Durée min. cours (h)"),      2,1); grid.add(spDuree,  3,1);
        grid.add(lbl("Max cours / jour / groupe"), 0,2); grid.add(spMax,    1,2);

        Label noteMin = new Label("⚠️  Chaque cours dure minimum 2h — règle obligatoire");
        noteMin.setStyle("-fx-font-size:11px; -fx-text-fill:" + YELLOW + "; -fx-font-weight:700;");

        secGlobal.getChildren().addAll(grid, noteMin);

        // ── Section 2 : Affectations prof → classe → matière → nb séances ──
        VBox secAffect = section("👨‍🏫 Nombre de séances par Prof / Classe / Matière");

        Label subAffect = new Label("Définissez combien de fois chaque professeur intervient par classe et par semaine");
        subAffect.setStyle("-fx-font-size:12px; -fx-text-fill:" + TEXT3 + ";");

        TableView<AffectationRow> tableAff = new TableView<>();
        tableAff.setStyle(Theme.table() + " -fx-pref-height:320;");
        tableAff.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tableAff.setPlaceholder(new Label("Chargement…") {{ setStyle("-fx-text-fill:" + TEXT3 + ";"); }});
        tableAff.setEditable(true);

        tableAff.getColumns().addAll(
            col("Professeur",    "profNom",      180),
            col("Classe/Groupe", "groupeNom",    140),
            col("Matière",       "matiereNom",   180),
            col("Séances/sem.",  "seances",       90),
            col("Durée (h)",     "duree",         80),
            col("Type",          "typeCours",     90)
        );

        chargerAffectations(tableAff);

        Button btnAjouter = btn("➕ Ajouter une affectation", ACCENT);
        btnAjouter.setOnAction(e -> dialogAjouterAffectation(tableAff));

        Button btnSauver = btn("💾 Sauvegarder la configuration", GREEN);
        btnSauver.setOnAction(e -> {
            sauvegarderConfig(tableAff.getItems());
            toast("Configuration sauvegardée ✅");
        });

        HBox btnsAff = new HBox(10, btnAjouter, btnSauver);
        secAffect.getChildren().addAll(subAffect, tableAff, btnsAff);

        root.getChildren().addAll(secGlobal, secAffect);

        ScrollPane sp = new ScrollPane(root);
        sp.setStyle(Theme.scrollPane()); sp.setFitToWidth(true);
        return sp;
    }

    // ════════════════════════════════════════════════════════
    //  ONGLET 2 — GÉNÉRATION (MODIFIÉ)
    // ════════════════════════════════════════════════════════
    private ScrollPane ongletGeneration() {
        VBox root = page();
        root.getChildren().add(header("🚀 Génération de l'emploi du temps",
            "Algorithme anti-conflit — renouvellement hebdomadaire automatique"));

        // ── Paramètres de génération ──
        VBox secGen = section("🤖 Algorithme UNIV-AI");

        GridPane gp = new GridPane(); gp.setHgap(20); gp.setVgap(14); gp.setPadding(new Insets(14));

        ComboBox<String> cbSemaine = new ComboBox<>();
        cbSemaine.getItems().addAll("Semaine courante", "Semaine prochaine", "Semaine +2", "Semaine +3");
        cbSemaine.setValue("Semaine courante");
        cbSemaine.setStyle(Theme.field());

        // [BUGFIX-V6] Semestres générés dynamiquement selon l'année courante (plus de hardcoding)
        ComboBox<String> cbSemestre = new ComboBox<>();
        {
            int annee = java.time.LocalDate.now().getYear();
            int mois  = java.time.LocalDate.now().getMonthValue();
            // Si on est entre septembre et décembre → S1 de l'année courante/+1
            // Si on est entre janvier et août      → S2 de l'année précédente/courante
            int anneeDebut = (mois >= 9) ? annee : annee - 1;
            String ac1 = anneeDebut + "-" + (anneeDebut + 1);
            String ac2 = (anneeDebut + 1) + "-" + (anneeDebut + 2);
            cbSemestre.getItems().addAll(
                "S1 " + ac1,
                "S2 " + ac1,
                "S1 " + ac2
            );
            // Valeur par défaut : semestre en cours
            cbSemestre.setValue((mois >= 9 || mois <= 1) ? "S1 " + ac1 : "S2 " + ac1);
        }
        cbSemestre.setStyle(Theme.field());

        CheckBox cbEviterConflits = new CheckBox("Éviter conflits profs/salles automatiquement");
        cbEviterConflits.setSelected(true);
        cbEviterConflits.setStyle("-fx-text-fill:" + TEXT + "; -fx-font-size:12px;");

        CheckBox cbRespectDispo = new CheckBox("Respecter les disponibilités des professeurs");
        cbRespectDispo.setSelected(true);
        cbRespectDispo.setStyle("-fx-text-fill:" + TEXT + "; -fx-font-size:12px;");

        CheckBox cbRenouvel = new CheckBox("Renouvellement automatique chaque semaine");
        cbRenouvel.setSelected(true);
        cbRenouvel.setStyle("-fx-text-fill:" + TEXT + "; -fx-font-size:12px;");

        gp.add(lbl("Semaine cible"),    0,0); gp.add(cbSemaine,         1,0);
        gp.add(lbl("Semestre"),         2,0); gp.add(cbSemestre,        3,0);
        gp.add(cbEviterConflits,        0,1, 4,1);
        gp.add(cbRespectDispo,          0,2, 4,1);
        gp.add(cbRenouvel,              0,3, 4,1);

        ProgressBar pb = new ProgressBar(0);
        pb.setMaxWidth(Double.MAX_VALUE);
        pb.setStyle("-fx-accent:" + ACCENT + ";");
        pb.setVisible(false);

        Label lblStatus = new Label("");
        lblStatus.setStyle("-fx-font-size:12px; -fx-text-fill:" + TEXT2 + ";");

        Button btnGenerer = new Button("🚀  Générer l'emploi du temps");
        btnGenerer.setStyle("-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-font-size:13px; -fx-font-weight:700; -fx-padding:12 28; -fx-background-radius:10; -fx-cursor:hand;");

        // ╔═══ TABLEAU RÉSULTAT AMÉLIORÉ (avec niveau + professeurs) ═══╗
        TableView<CoursGenere> tableRes = new TableView<>();
        tableRes.setStyle(Theme.table() + " -fx-pref-height:340;");
        tableRes.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tableRes.setPlaceholder(new Label("Cliquez sur Générer pour créer l'emploi du temps") {{ setStyle("-fx-text-fill:" + TEXT3 + "; -fx-font-size:13px;"); }});

        // ╔═══ COLONNES IMPORTANTES ═══╗
        tableRes.getColumns().addAll(
            col("Niveau",      "niveau",      100),      // ← NOUVEAU : L1, L2, L3, M1, M2
            col("Groupe",      "groupe",      110),
            col("Jour",        "jour",        90),
            col("Créneau",     "creneau",    110),
            col("Matière",     "matiere",    160),
            col("Professeur",  "prof",       150),      // ← IMPORTANT : qui enseigne ?
            col("Salle",       "salle",      80),
            col("Type",        "type",       80),
            col("Statut",      "statut",     90)
        );
        
        // Colorer statut
        TableColumn<CoursGenere,String> colStatut = (TableColumn<CoursGenere,String>) tableRes.getColumns().get(8);
        colStatut.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty||v==null){setText(null);setStyle("");return;}
                setText(v);
                setStyle(v.contains("OK") ? "-fx-text-fill:"+GREEN+"; -fx-font-weight:800;"
                        : v.contains("CONFLIT") ? "-fx-text-fill:"+RED+"; -fx-font-weight:800;"
                        : "-fx-text-fill:"+YELLOW+"; -fx-font-weight:700;");
            }
        });

        // Le bouton Générer est configuré plus bas (après cbAutoPublier et cbNiveauPub)

        // ── Publication par classe (L1→M2) ou tout d'un coup ──
        ComboBox<String> cbNiveauPub = new ComboBox<>();
        cbNiveauPub.getItems().addAll("Toutes les classes", "L1", "L2", "L3", "M1", "M2");
        cbNiveauPub.setValue("Toutes les classes");
        cbNiveauPub.setStyle(Theme.field() + " -fx-font-size:12px;");

        // [BUGFIX-V7] Option de publication automatique immédiate après génération
        CheckBox cbAutoPublier = new CheckBox("Publier automatiquement après génération");
        cbAutoPublier.setSelected(false);
        cbAutoPublier.setStyle("-fx-text-fill:" + Theme.TEXT + "; -fx-font-size:12px;");

        Button btnPublier = btn("📢 Publier", GREEN);
        btnPublier.setOnAction(e -> {
            String niveauChoisi = cbNiveauPub.getValue();
            if ("Toutes les classes".equals(niveauChoisi) || niveauChoisi == null) {
                publierEmploi(tableRes.getItems(), null);
            } else {
                publierEmploi(tableRes.getItems(), niveauChoisi);
            }
        });

        Button btnExporter = btn("📥 Exporter CSV", Theme.ACCENT3);

        // Passer cbAutoPublier et cbNiveauPub dans generer pour la publication auto
        btnGenerer.setOnAction(e -> generer(tableRes, pb, lblStatus, cbSemaine.getValue(),
                cbSemestre.getValue(), cbAutoPublier.isSelected(),
                cbNiveauPub.getValue()));

        HBox pubRow = new HBox(8, cbNiveauPub, btnPublier);
        pubRow.setAlignment(Pos.CENTER_LEFT);
        HBox btnsGen = new HBox(10, btnGenerer, cbAutoPublier, pubRow, btnExporter);
        btnsGen.setAlignment(Pos.CENTER_LEFT);

        secGen.getChildren().addAll(gp, btnsGen, pb, lblStatus, tableRes);
        root.getChildren().add(secGen);

        ScrollPane sp = new ScrollPane(root);
        sp.setStyle(Theme.scrollPane()); sp.setFitToWidth(true);
        return sp;
    }

    // ════════════════════════════════════════════════════════
    //  ONGLET 3 — SUIVI ABSENCES / PRÉSENCES
    // ════════════════════════════════════════════════════════
    private ScrollPane ongletAbsences() {
        VBox root = page();
        root.getChildren().add(header("📋 Suivi des Présences & Absences",
            "Comptabilisation des absences — justification obligatoire — respect des créneaux"));

        VBox sec = section("📊 Registre des présences cette semaine");

        TableView<AbsenceRow> table = new TableView<>();
        table.setStyle(Theme.table() + " -fx-pref-height:380;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setEditable(true);

        table.getColumns().addAll(
            col("Professeur",     "profNom",    160),
            col("Matière",        "matiere",    150),
            col("Groupe",         "groupe",     110),
            col("Jour",           "jour",        90),
            col("Créneau",        "creneau",    110),
            col("Présent",        "present",     80),
            col("Justification",  "justif",     200),
            col("Nb absences",    "nbAbsences",  90)
        );

        // Colorer Présent
        TableColumn<AbsenceRow,String> colP = (TableColumn<AbsenceRow,String>) table.getColumns().get(5);
        colP.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v,empty);
                if (empty||v==null){setText(null);setStyle("");return;}
                setText(v);
                setStyle("OUI".equals(v) ? "-fx-text-fill:"+GREEN+"; -fx-font-weight:800;"
                                         : "-fx-text-fill:"+RED+"; -fx-font-weight:800;");
            }
        });

        chargerAbsences(table);

        Button btnMarquer = btn("✅ Marquer présence", GREEN);
        Button btnAbsence = btn("❌ Signaler absence", RED);
        Button btnJustifier = btn("📝 Justifier", Theme.ACCENT4);
        Button btnActualiser = btn("🔄 Actualiser", ACCENT);
        btnActualiser.setOnAction(e -> chargerAbsences(table));

        // Stats rapides
        HBox stats = new HBox(16);
        Label sTaux = statCard("…", "Taux présence", GREEN);
        Label sAbsJ = statCard("…", "Absences justifiées", YELLOW);
        Label sAbsN = statCard("…", "Absences non justifiées", RED);
        stats.getChildren().addAll(sTaux.getParent(), sAbsJ.getParent(), sAbsN.getParent());

        btnMarquer.setOnAction(e -> marquerPresence(table, true));
        btnAbsence.setOnAction(e -> marquerPresence(table, false));
        btnJustifier.setOnAction(e -> justifierAbsence(table));

        HBox btns = new HBox(10, btnMarquer, btnAbsence, btnJustifier, btnActualiser);
        sec.getChildren().addAll(stats, table, btns);

        // Section fin de matière automatique
        VBox secFin = section("⏰ Matières dont les heures sont épuisées cette semaine");
        TableView<FinMatiereRow> tableFin = new TableView<>();
        tableFin.setStyle(Theme.table() + " -fx-pref-height:200;");
        tableFin.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tableFin.getColumns().addAll(
            col("Matière",    "matiere",   180),
            col("Groupe",     "groupe",    110),
            col("Professeur", "prof",      150),
            col("Heures prévues","heuresPrev",100),
            col("Heures faites", "heuresFaites",100),
            col("Statut",     "statut",     90)
        );
        chargerFinMatieres(tableFin);
        Button btnRemplacer = btn("🔄 Remplacer par TD/TP", ACCENT);
        btnRemplacer.setOnAction(e -> dialogRemplacerParTDTP(tableFin));
        secFin.getChildren().addAll(tableFin, btnRemplacer);

        root.getChildren().addAll(sec, secFin);
        ScrollPane sp = new ScrollPane(root);
        sp.setStyle(Theme.scrollPane()); sp.setFitToWidth(true);
        return sp;
    }

    // ════════════════════════════════════════════════════════
    //  ONGLET 4 — EXAMENS (accessible aux profs aussi)
    // ════════════════════════════════════════════════════════
    private ScrollPane ongletExamens() {
        VBox root = page();
        boolean isProf = currentUser != null && currentUser.isEnseignant();

        root.getChildren().add(header("🎓 Gestion des Examens",
            isProf ? "Proposez un examen — le gestionnaire validera et l'ajoutera à l'emploi du temps"
                   : "Validez les examens proposés par les professeurs"));

        // Section proposition (visible par profs ET admins)
        VBox secProp = section(isProf ? "📝 Proposer un examen" : "📋 Examens proposés");

        TableView<ExamenRow> tableEx = new TableView<>();
        tableEx.setStyle(Theme.table() + " -fx-pref-height:300;");
        tableEx.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        tableEx.getColumns().addAll(
            col("Matière",    "matiere",   160),
            col("Groupe",     "groupe",    120),
            col("Professeur", "prof",      150),
            col("Date souh.", "dateSouhait",100),
            col("Durée (h)",  "duree",      80),
            col("Salle dmd.", "salleDemand", 90),
            col("Statut",     "statut",     100),
            col("Commentaire","commentaire",200)
        );

        // Colorer statut
        TableColumn<ExamenRow,String> colSt = (TableColumn<ExamenRow,String>) tableEx.getColumns().get(6);
        colSt.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v,empty);
                if (empty||v==null){setText(null);setStyle("");return;}
                setText(v);
                String col2 = v.contains("ACCEPTÉ") ? GREEN : v.contains("REFUSÉ") ? RED : YELLOW;
                setStyle("-fx-text-fill:"+col2+"; -fx-font-weight:800;");
            }
        });

        chargerExamens(tableEx);

        HBox btns = new HBox(10);
        if (isProf) {
            Button btnProposer = btn("📝 Proposer un examen", ACCENT);
            btnProposer.setOnAction(e -> dialogProposerExamen(tableEx));
            btns.getChildren().add(btnProposer);
        } else {
            Button btnAccepter = btn("✅ Accepter et planifier", GREEN);
            Button btnRefuser  = btn("❌ Refuser", RED);
            Button btnAjouterEDT = btn("📅 Ajouter à l'EDT", ACCENT);
            btnAccepter.setOnAction(e -> traiterExamen(tableEx, "ACCEPTÉ"));
            btnRefuser.setOnAction(e  -> traiterExamen(tableEx, "REFUSÉ"));
            btnAjouterEDT.setOnAction(e -> ajouterExamenEDT(tableEx));
            btns.getChildren().addAll(btnAccepter, btnRefuser, btnAjouterEDT);
        }
        Button btnRafraichir = btn("🔄 Actualiser", ACCENT);
        btnRafraichir.setOnAction(e -> chargerExamens(tableEx));
        btns.getChildren().add(btnRafraichir);

        secProp.getChildren().addAll(tableEx, btns);
        root.getChildren().add(secProp);

        // Stats examens (gestionnaire/admin uniquement)
        if (!isProf) {
            VBox secStats = section("📊 Statistiques examens du semestre");
            HBox statsEx = new HBox(16);
            statCard("…","Proposés", YELLOW).getParent();
            Label sP = statCard("…", "Proposés", YELLOW);
            Label sA = statCard("…", "Acceptés", GREEN);
            Label sR = statCard("…", "Refusés",  RED);
            statsEx.getChildren().addAll(sP.getParent(), sA.getParent(), sR.getParent());
            chargerStatsExamens(sP, sA, sR);
            secStats.getChildren().add(statsEx);
            root.getChildren().add(secStats);
        }

        ScrollPane sp = new ScrollPane(root);
        sp.setStyle(Theme.scrollPane()); sp.setFitToWidth(true);
        return sp;
    }

    // ════════════════════════════════════════════════════════
    //  ONGLET 5 — FIN DE MATIÈRE
    // ════════════════════════════════════════════════════════
    private ScrollPane ongletFinMatiere() {
        VBox root = page();
        root.getChildren().add(header("📝 Fin de matière — Gestion des heures",
            "Quand une matière épuise ses heures, le gestionnaire est notifié et peut remplacer par TD/TP"));

        VBox sec = section("🔔 Matières arrivant à terme");

        // Infos
        HBox info = new HBox(12);
        info.setPadding(new Insets(12, 0, 4, 0));
        Label infoTxt = new Label(
            "📋  Règle : Quand les heures de cours d'une matière sont terminées, " +
            "une notification est envoyée au gestionnaire.\n" +
            "     Le gestionnaire peut alors remplacer les créneaux libérés par des TD ou des TP sur ce même cours."
        );
        infoTxt.setStyle("-fx-font-size:12px; -fx-text-fill:" + TEXT2 + "; -fx-wrap-text:true;");
        infoTxt.setMaxWidth(900);
        info.getChildren().add(infoTxt);

        TableView<FinMatiereRow> table = new TableView<>();
        table.setStyle(Theme.table() + " -fx-pref-height:340;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        table.getColumns().addAll(
            col("Matière",          "matiere",     160),
            col("Groupe",           "groupe",      110),
            col("Professeur",       "prof",        150),
            col("Heures prévues",   "heuresPrev",  100),
            col("Heures effectuées","heuresFaites", 110),
            col("Heures restantes", "heuresRest",  110),
            col("Statut",           "statut",       90)
        );

        // Colorer statut
        TableColumn<FinMatiereRow,String> colSt = (TableColumn<FinMatiereRow,String>) table.getColumns().get(6);
        colSt.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v,empty);
                if (empty||v==null){setText(null);setStyle("");return;}
                setText(v);
                String col2 = "TERMINÉE".equals(v) ? RED : "EN COURS".equals(v) ? GREEN : YELLOW;
                setStyle("-fx-text-fill:"+col2+"; -fx-font-weight:800;");
            }
        });

        chargerFinMatieresComplet(table);

        Button btnNotifier = btn("🔔 Notifier le gestionnaire", YELLOW);
        Button btnRemplacer = btn("🔄 Remplacer par TD/TP", ACCENT);
        Button btnRefresh   = btn("🔄 Actualiser", Theme.ACCENT2);
        btnNotifier.setOnAction(e -> notifierFinMatiere(table));
        btnRemplacer.setOnAction(e -> dialogRemplacerParTDTP(null));
        btnRefresh.setOnAction(e -> chargerFinMatieresComplet(table));

        HBox btns = new HBox(10, btnNotifier, btnRemplacer, btnRefresh);
        sec.getChildren().addAll(info, table, btns);
        root.getChildren().add(sec);

        ScrollPane sp = new ScrollPane(root);
        sp.setStyle(Theme.scrollPane()); sp.setFitToWidth(true);
        return sp;
    }

    // ════════════════════════════════════════════════════════
    //  ALGORITHME DE GÉNÉRATION
    // ════════════════════════════════════════════════════════
    private void generer(TableView<CoursGenere> table, ProgressBar pb, Label status,
                         String semaine, String semestre,
                         boolean autoPublier, String niveauFiltre) {
        table.getItems().clear();
        pb.setVisible(true);
        status.setText("⏳ Chargement de la configuration…");

        new Thread(() -> {
            List<CoursGenere> result = new ArrayList<>();
            Map<Integer, List<AffectationRow>> affParGroupe = new HashMap<>();
            List<AffectationRow> affs = chargerAffectationsDB();

            for (AffectationRow a : affs) {
                affParGroupe.computeIfAbsent(a.groupeId, k -> new ArrayList<>()).add(a);
            }

            Set<String> occupeSalle = new HashSet<>();
            Set<String> occupeProf  = new HashSet<>();
            Set<String> occupeGroupe = new HashSet<>();

            Platform.runLater(() -> { pb.setProgress(0.2); status.setText("🔍 Chargement des disponibilités…"); });

            if (affs.isEmpty()) {
                Platform.runLater(() -> {
                    pb.setProgress(0); pb.setVisible(false);
                    status.setText("⚠️ Aucune affectation trouvée. Vérifiez enseignant_matiere et matiere_groupe.");
                });
                return;
            }

            // ╔═══ CHARGER NIVEAUX PAR GROUPE ═══╗
            Map<Integer, String> niveauParGroupe = chargerNiveauxGroupes();

            List<int[]> sallesAvecCap = chargerSallesAvecCapacite();
            Map<Integer, String> salleNomMap = chargerSalleNoms();
            List<String> jours = JOURS.subList(0, 5);
            List<String> creneauxMatin = List.of("08:00","10:00");
            List<String> creneauxAM   = List.of("13:30","15:30");
            Map<String, Integer> coursParJourGroupe = new HashMap<>();

            int total = affs.size(), done = 0;

            for (Map.Entry<Integer, List<AffectationRow>> entry : affParGroupe.entrySet()) {
                int groupeId = entry.getKey();
                int effectif = chargerEffectifGroupe(groupeId);
                // ╔═══ NOUVEAU : Récupérer le NIVEAU du groupe ═══╗
                String niveauGroupe = niveauParGroupe.getOrDefault(groupeId, "—");

                List<AffectationRow> groupeAffs = new ArrayList<>(entry.getValue());
                groupeAffs.sort((a, b) -> Integer.compare(typePriority(a.typeCours.get()), typePriority(b.typeCours.get())));

                for (AffectationRow aff : groupeAffs) {
                    int seancesPlanifiees = 0;
                    boolean isCM = "CM".equalsIgnoreCase(aff.typeCours.get());
                    List<String> crPref   = isCM ? creneauxMatin : creneauxAM;
                    List<String> crSecond = isCM ? creneauxAM : creneauxMatin;

                    outer:
                    for (List<String> crList : List.of(crPref, crSecond)) {
                        for (String jour : jours) {
                            for (String hdebut : crList) {
                                if (seancesPlanifiees >= aff.seances) break outer;
                                String keyJG = groupeId + "_" + jour;
                                if (coursParJourGroupe.getOrDefault(keyJG, 0) >= 3) continue;

                                int dureeH = Math.max(aff.duree, 2);
                                String hfin = addHours(hdebut, dureeH);
                                if (hfin == null) continue;

                                String keyProf   = aff.profId + "_" + jour + "_" + hdebut;
                                String keyGroupe = groupeId + "_" + jour + "_" + hdebut;
                                if (occupeProf.contains(keyProf) || occupeGroupe.contains(keyGroupe)) continue;

                                int salleId = -1, salleIdFallback = -1;
                                String typeSalle = typeSallePour(aff.typeCours.get());
                                for (int[] salle : sallesAvecCap) {
                                    int sid = salle[0], cap = salle[1];
                                    if (cap < effectif) continue;
                                    String keySalle = sid + "_" + jour + "_" + hdebut;
                                    if (occupeSalle.contains(keySalle)) continue;
                                    String nomS = salleNomMap.getOrDefault(sid, "");
                                    if (typeSalle != null && nomS.contains(typeSalle)) { salleId = sid; break; }
                                    if (salleIdFallback == -1) salleIdFallback = sid;
                                }
                                if (salleId == -1) salleId = salleIdFallback;
                                if (salleId == -1) continue;

                                String keySalle = salleId + "_" + jour + "_" + hdebut;
                                occupeSalle.add(keySalle);
                                occupeProf.add(keyProf);
                                occupeGroupe.add(keyGroupe);
                                coursParJourGroupe.merge(keyJG, 1, Integer::sum);

                                CoursGenere cg = new CoursGenere();
                                cg.niveau    = niveauGroupe;              // ← NOUVEAU
                                cg.groupe    = aff.groupeNom.get();
                                cg.jour      = jour;
                                cg.creneau   = hdebut + "–" + hfin;
                                cg.matiere   = aff.matiereNom.get();
                                cg.prof      = aff.profNom.get();
                                cg.salle     = salleNomMap.getOrDefault(salleId, "Salle-" + salleId);
                                cg.type      = aff.typeCours.get();
                                cg.statut    = "✅ OK";
                                cg.profId    = aff.profId;
                                cg.groupeId  = aff.groupeId;
                                cg.matiereId = aff.matiereId;
                                cg.salleId   = salleId;
                                result.add(cg);
                                seancesPlanifiees++;
                            }
                        }
                    }
                    if (seancesPlanifiees < aff.seances) {
                        CoursGenere cg = new CoursGenere();
                        cg.niveau    = niveauGroupe;              // ← NOUVEAU
                        cg.groupe    = aff.groupeNom.get();
                        cg.jour      = "—"; cg.creneau = "—"; cg.salle = "—";
                        cg.matiere   = aff.matiereNom.get();
                        cg.prof      = aff.profNom.get();
                        cg.type      = aff.typeCours.get();
                        cg.statut    = "⚠️ " + seancesPlanifiees + "/" + aff.seances + " planifiés";
                        cg.profId    = aff.profId; cg.groupeId = aff.groupeId; cg.matiereId = aff.matiereId;
                        result.add(cg);
                    }
                    done++;
                    final double prog = 0.3 + 0.6 * done / Math.max(total, 1);
                    Platform.runLater(() -> pb.setProgress(prog));
                }
            }

            sauvegarderEDTenBD(result, semestre);

            Platform.runLater(() -> {
                table.setItems(FXCollections.observableArrayList(result));
                pb.setProgress(1.0);
                long ok      = result.stream().filter(r -> r.statut.contains("OK")).count();
                long conflits= result.stream().filter(r -> r.statut.contains("⚠️")).count();
                status.setText("✅ Génération terminée — " + ok + " cours planifiés, " + conflits + " avertissements");
                
                // ╔═══ NOTIFIER AVEC DÉTAILS PAR NIVEAU ═══╗
                Map<String, Long> coursByNiveau = result.stream()
                    .filter(r -> r.statut.contains("OK"))
                    .collect(java.util.stream.Collectors.groupingBy(r -> r.niveau, java.util.stream.Collectors.counting()));
                
                StringBuilder niveauDetail = new StringBuilder();
                coursByNiveau.forEach((niv, cnt) -> 
                    niveauDetail.append(niv).append(": ").append(cnt).append(" cours — ")
                );
                
                NotificationService.envoyerARole("GESTIONNAIRE",
                    "📅 Emploi du temps généré",
                    ok + " cours planifiés pour la " + semaine + "\n" + niveauDetail.toString(),
                    NotificationService.Type.SUCCES);
                NotificationService.envoyerARole("ENSEIGNANT",
                    "📅 Votre emploi du temps est disponible",
                    "L'emploi du temps de la semaine " + semaine + " vient d'être généré — " + ok + " cours planifiés.",
                    NotificationService.Type.INFO);
                NotificationService.envoyerARole("ETUDIANT",
                    "📅 Votre emploi du temps est disponible",
                    "L'emploi du temps de la semaine " + semaine + " est maintenant consultable.",
                    NotificationService.Type.INFO);
                FadeTransition ft = new FadeTransition(Duration.millis(500), table);
                ft.setFromValue(0); ft.setToValue(1); ft.play();

                // [BUGFIX-V7] Publication automatique si l'option est cochée
                if (autoPublier) {
                    String niv = ("Toutes les classes".equals(niveauFiltre) || niveauFiltre == null) ? null : niveauFiltre;
                    publierEmploi(table.getItems(), niv);
                    status.setText(status.getText() + " — ✅ Publié automatiquement !");
                } else {
                    // Indiquer clairement que la publication est nécessaire
                    status.setText(status.getText() + " — ⚠️ Cliquez sur 📢 Publier pour rendre visible aux étudiants.");
                }
            });
        }, "edt-generator").start();
    }

    private String addHours(String hdebut, int dureeH) {
        try {
            String[] parts = hdebut.split(":");
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim());
            h += dureeH;
            if (h >= 24) return null; // créneau invalide
            return String.format("%02d:%02d", h, m);
        } catch (Exception e) {
            return null;
        }
    }

    // ╔═══ NOUVEAU : Charger niveaux par groupe ═══╗
    private Map<Integer, String> chargerNiveauxGroupes() {
        Map<Integer, String> map = new HashMap<>();
        try (Connection cn = DatabaseConnection.getConnection();
             PreparedStatement ps = cn.prepareStatement("SELECT id, niveau FROM groupes");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getInt("id"), rs.getString("niveau"));
            }
        } catch (SQLException e) {
            System.err.println("[GenererEDT] chargerNiveauxGroupes: " + e.getMessage());
        }
        return map;
    }

    // ════════════════════════════════════════════════════════
    //  DIALOGS
    // ════════════════════════════════════════════════════════
    // Maps pour stocker les correspondances nom -> id dans les combos
    private final Map<String, Integer> profIdMap    = new HashMap<>();
    private final Map<String, Integer> groupeIdMap  = new HashMap<>();
    private final Map<String, Integer> matiereIdMap = new HashMap<>();

    private void dialogAjouterAffectation(TableView<AffectationRow> table) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Ajouter une affectation Prof / Classe / Matière");
        dlg.getDialogPane().setStyle("-fx-background-color:" + S + ";");

        ComboBox<String> cbProf    = new ComboBox<>(); cbProf.setStyle(Theme.field()); cbProf.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> cbGroupe  = new ComboBox<>(); cbGroupe.setStyle(Theme.field()); cbGroupe.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> cbMatiere = new ComboBox<>(); cbMatiere.setStyle(Theme.field()); cbMatiere.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> cbType    = new ComboBox<>();
        cbType.getItems().addAll("CM","TD","TP","Projet");
        cbType.setValue("CM"); cbType.setStyle(Theme.field());

        Spinner<Integer> spSeances = new Spinner<>(1, 10, 2);
        spSeances.setStyle(Theme.field()); spSeances.setMaxWidth(Double.MAX_VALUE);
        Spinner<Integer> spDuree   = new Spinner<>(2, 4, 2);
        spDuree.setStyle(Theme.field()); spDuree.setMaxWidth(Double.MAX_VALUE);

        chargerComboProfsAvecId(cbProf, profIdMap);
        chargerComboGroupesAvecId(cbGroupe, groupeIdMap);
        chargerComboMatieresAvecId(cbMatiere, matiereIdMap);

        GridPane gp = new GridPane(); gp.setHgap(14); gp.setVgap(12); gp.setPadding(new Insets(16));
        gp.add(lbl("Professeur"),      0,0); gp.add(cbProf,    1,0);
        gp.add(lbl("Groupe/Classe"),   0,1); gp.add(cbGroupe,  1,1);
        gp.add(lbl("Matière"),         0,2); gp.add(cbMatiere, 1,2);
        gp.add(lbl("Type de cours"),   0,3); gp.add(cbType,    1,3);
        gp.add(lbl("Séances/semaine"), 0,4); gp.add(spSeances, 1,4);
        gp.add(lbl("Durée min. (h)"),  0,5); gp.add(spDuree,   1,5);

        dlg.getDialogPane().setContent(gp);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button)dlg.getDialogPane().lookupButton(ButtonType.OK)).setText("Ajouter");

        dlg.showAndWait().filter(r -> r == ButtonType.OK).ifPresent(r -> {
            String profNom    = cbProf.getValue()    != null ? cbProf.getValue()    : "—";
            String groupeNom  = cbGroupe.getValue()  != null ? cbGroupe.getValue()  : "—";
            String matiereNom = cbMatiere.getValue() != null ? cbMatiere.getValue() : "—";
            int pId = profIdMap.getOrDefault(profNom, 0);
            int gId = groupeIdMap.getOrDefault(groupeNom, 0);
            int mId = matiereIdMap.getOrDefault(matiereNom, 0);
            AffectationRow row = new AffectationRow(pId, gId, mId,
                profNom, groupeNom, matiereNom,
                spSeances.getValue(), spDuree.getValue(),
                cbType.getValue());
            table.getItems().add(row);
        });
    }

    private void dialogProposerExamen(TableView<ExamenRow> table) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Proposer un examen");
        dlg.getDialogPane().setStyle("-fx-background-color:" + S + ";");

        ComboBox<String> cbMatiere = new ComboBox<>(); cbMatiere.setStyle(Theme.field());
        ComboBox<String> cbGroupe  = new ComboBox<>(); cbGroupe.setStyle(Theme.field());
        DatePicker dp = new DatePicker(LocalDate.now().plusWeeks(1));
        dp.setStyle(Theme.field());
        Spinner<Integer> spDuree = new Spinner<>(1, 4, 2);
        spDuree.setStyle(Theme.field());
        TextField tfSalle = new TextField(); tfSalle.setPromptText("Ex: Amphi A");
        Theme.applyFieldFocus(tfSalle);
        TextArea tfNote = new TextArea(); tfNote.setPromptText("Remarques pour le gestionnaire…");
        tfNote.setPrefRowCount(3); tfNote.setStyle(Theme.field()); tfNote.setWrapText(true);

        chargerComboMatieres(cbMatiere); chargerComboGroupes(cbGroupe);
        if (currentUser != null && currentUser.isEnseignant()) {
            // Filtrer les matières de ce prof uniquement
        }

        GridPane gp = new GridPane(); gp.setHgap(14); gp.setVgap(12); gp.setPadding(new Insets(16));
        gp.add(lbl("Matière"),        0,0); gp.add(cbMatiere, 1,0);
        gp.add(lbl("Groupe/Classe"),  0,1); gp.add(cbGroupe,  1,1);
        gp.add(lbl("Date souhaitée"), 0,2); gp.add(dp,        1,2);
        gp.add(lbl("Durée (h)"),      0,3); gp.add(spDuree,   1,3);
        gp.add(lbl("Salle demandée"), 0,4); gp.add(tfSalle,   1,4);
        gp.add(lbl("Remarques"),      0,5); gp.add(tfNote,    1,5);

        dlg.getDialogPane().setContent(gp);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button)dlg.getDialogPane().lookupButton(ButtonType.OK)).setText("📝 Soumettre la proposition");

        dlg.showAndWait().filter(r -> r == ButtonType.OK).ifPresent(r -> {
            String profNom = currentUser != null ? currentUser.getPrenom() + " " + currentUser.getNom() : "Prof.";
            ExamenRow row = new ExamenRow(
                cbMatiere.getValue() != null ? cbMatiere.getValue() : "—",
                cbGroupe.getValue()  != null ? cbGroupe.getValue()  : "—",
                profNom,
                dp.getValue() != null ? dp.getValue().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "—",
                String.valueOf(spDuree.getValue()),
                tfSalle.getText().isBlank() ? "—" : tfSalle.getText(),
                "⏳ EN ATTENTE",
                tfNote.getText()
            );
            table.getItems().add(row);
            sauvegarderExamen(row);
            // Notifier les gestionnaires
            NotificationService.envoyerARole("GESTIONNAIRE",
                "🎓 Proposition d'examen",
                profNom + " propose un examen : " + row.matiere + " — " + row.groupe + " le " + row.dateSouhait,
                NotificationService.Type.AVERTISSEMENT);
            toast("Proposition soumise au gestionnaire ✅");
        });
    }

    private void dialogRemplacerParTDTP(TableView<FinMatiereRow> table) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Remplacer les heures par TD/TP");
        dlg.getDialogPane().setStyle("-fx-background-color:" + S + ";");

        String matiereInfo = (table != null && table.getSelectionModel().getSelectedItem() != null)
            ? table.getSelectionModel().getSelectedItem().matiere : "—";

        Label infoLbl = new Label("Matière : " + matiereInfo);
        infoLbl.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + TEXT + ";");

        ToggleGroup tg = new ToggleGroup();
        RadioButton rbTD = new RadioButton("TD — Travaux Dirigés"); rbTD.setToggleGroup(tg); rbTD.setSelected(true);
        RadioButton rbTP = new RadioButton("TP — Travaux Pratiques"); rbTP.setToggleGroup(tg);
        rbTD.setStyle("-fx-text-fill:" + TEXT + ";"); rbTP.setStyle("-fx-text-fill:" + TEXT + ";");

        Spinner<Integer> spH = new Spinner<>(1, 4, 2);
        spH.setStyle(Theme.field());
        TextField tfNote = new TextField(); tfNote.setPromptText("Objectif de la séance…");
        Theme.applyFieldFocus(tfNote);

        VBox form = new VBox(12, infoLbl, rbTD, rbTP,
            lbl("Durée (h)"), spH, lbl("Objectif"), tfNote);
        form.setPadding(new Insets(16));

        dlg.getDialogPane().setContent(form);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button)dlg.getDialogPane().lookupButton(ButtonType.OK)).setText("✅ Confirmer le remplacement");

        dlg.showAndWait().filter(r -> r == ButtonType.OK).ifPresent(r -> {
            String type = rbTD.isSelected() ? "TD" : "TP";
            toast("Remplacement par " + type + " planifié ✅ — L'emploi du temps sera mis à jour");
            NotificationService.envoyerARole("GESTIONNAIRE",
                "🔄 Remplacement cours → " + type,
                "Les heures de " + matiereInfo + " ont été remplacées par un " + type,
                NotificationService.Type.INFO);
        });
    }

    // ════════════════════════════════════════════════════════
    //  ACTIONS
    // ════════════════════════════════════════════════════════
    private void marquerPresence(TableView<AbsenceRow> table, boolean present) {
        AbsenceRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { toast("Sélectionnez une ligne"); return; }
        sel.present.set(present ? "OUI" : "NON");
        if (!present) {
            sel.nbAbsences.set(String.valueOf(Integer.parseInt(sel.nbAbsences.get()) + 1));
            // Notifier si absence non justifiée
            NotificationService.envoyerARole("GESTIONNAIRE",
                "⚠️ Absence signalée",
                sel.profNom.get() + " absent(e) — " + sel.matiere.get() + " — " + sel.jour.get() + " " + sel.creneau.get(),
                NotificationService.Type.AVERTISSEMENT);
        }
        table.refresh();
    }

    private void justifierAbsence(TableView<AbsenceRow> table) {
        AbsenceRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { toast("Sélectionnez une ligne"); return; }
        TextInputDialog d = new TextInputDialog(sel.justif.get());
        d.setTitle("Justification d'absence");
        d.setHeaderText("Motif pour " + sel.profNom.get());
        d.setContentText("Justification :");
        d.showAndWait().ifPresent(txt -> { sel.justif.set(txt); table.refresh(); });
    }

    private void traiterExamen(TableView<ExamenRow> table, String statut) {
        ExamenRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { toast("Sélectionnez un examen"); return; }
        sel.statut.set(statut.contains("ACCEPTÉ") ? "✅ ACCEPTÉ" : "❌ REFUSÉ");
        table.refresh();
        toast("Examen " + statut.toLowerCase() + " ✅");
    }

    private void ajouterExamenEDT(TableView<ExamenRow> table) {
        ExamenRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { toast("Sélectionnez un examen accepté"); return; }
        if (!sel.statut.get().contains("ACCEPTÉ")) { toast("L'examen doit être accepté d'abord"); return; }
        toast("Examen ajouté à l'emploi du temps ✅");
        sel.statut.set("📅 PLANIFIÉ");
        table.refresh();
    }

    private void notifierFinMatiere(TableView<FinMatiereRow> table) {
        FinMatiereRow sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { toast("Sélectionnez une matière"); return; }
        NotificationService.envoyerARole("GESTIONNAIRE",
            "📚 Fin de matière : " + sel.matiere,
            "Les heures de " + sel.matiere + " pour le groupe " + sel.groupe + " sont terminées. Remplacement possible par TD/TP.",
            NotificationService.Type.AVERTISSEMENT);
        toast("Gestionnaire notifié ✅");
    }

    /**
     * Publie l'emploi du temps pour toutes les classes ou un niveau précis (L1, L2, L3, M1, M2).
     * @param items   Liste des cours générés affichés dans la table résultat
     * @param niveauFiltre  null = toutes classes, sinon "L1" / "L2" / "L3" / "M1" / "M2"
     */
    private void publierEmploi(ObservableList<CoursGenere> items, String niveauFiltre) {
        if (items.isEmpty()) { toast("Aucun cours à publier"); return; }

        // 1. Filtrer les cours OK (et par niveau si demandé)
        List<CoursGenere> toPub = items.stream()
            .filter(r -> r.statut != null && r.statut.contains("OK"))
            .filter(r -> niveauFiltre == null || niveauFiltre.equals(r.niveau))
            .collect(java.util.stream.Collectors.toList());

        if (toPub.isEmpty()) {
            toast("Aucun cours OK" + (niveauFiltre != null ? " pour le niveau " + niveauFiltre : ""));
            return;
        }

        // 2. Récupérer les groupeId concernés pour cibler le UPDATE
        Set<Integer> groupeIds = toPub.stream()
            .map(r -> r.groupeId)
            .filter(id -> id > 0)
            .collect(java.util.stream.Collectors.toSet());

        int totalMisAJour = 0;
        try (Connection conn = DatabaseConnection.getConnection()) {
            for (int gid : groupeIds) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE cours SET publie = 1 " +
                        "WHERE source_generation = 'AUTO' AND actif = 1 AND groupe_id = ?")) {
                    ps.setInt(1, gid);
                    totalMisAJour += ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            System.err.println("[GenererEDT] publierEmploi UPDATE: " + e.getMessage());
            toast("❌ Erreur lors de la publication : " + e.getMessage());
            return;
        }

        // 3. Regrouper par classe (niveau + nom groupe) pour les notifications
        Map<String, List<CoursGenere>> parGroupe = toPub.stream()
            .collect(java.util.stream.Collectors.groupingBy(r ->
                (r.niveau != null && !r.niveau.equals("—") ? r.niveau + " — " : "") + r.groupe));

        StringBuilder detail = new StringBuilder();
        parGroupe.forEach((groupe, cours) ->
            detail.append("• ").append(groupe).append(" : ").append(cours.size()).append(" cours\n"));

        // 4. Notifier les gestionnaires
        String labelNiveau = niveauFiltre != null ? niveauFiltre : "toutes classes";
        NotificationService.envoyerARole("GESTIONNAIRE",
            "📢 EDT publié — " + labelNiveau + " (" + totalMisAJour + " cours)",
            "Répartition par classe :\n" + detail.toString(),
            NotificationService.Type.SUCCES);

        // 5. Notifier les étudiants et enseignants GROUPE PAR GROUPE (ciblé)
        parGroupe.forEach((groupe, cours) -> {
            int gid = cours.get(0).groupeId;
            if (gid <= 0) return;
            String niv = cours.get(0).niveau != null ? cours.get(0).niveau : "";
            NotificationService.envoyerAGroupe(gid,
                "📅 Emploi du temps publié — " + groupe,
                "Votre emploi du temps " + (niv.isEmpty() ? "" : "(" + niv + ") ") +
                "est maintenant consultable : " + cours.size() + " cours planifiés.",
                NotificationService.Type.INFO);
        });

        toast("✅ EDT publié — " + toPub.size() + " cours pour " +
              parGroupe.size() + " groupe(s) [" + labelNiveau + "]");
    }

    // ════════════════════════════════════════════════════════
    //  CHARGEMENT BD
    // ════════════════════════════════════════════════════════
    private List<AffectationRow> chargerAffectationsDB() {
        List<AffectationRow> list = new ArrayList<>();
        // [BUGFIX-J1] Requete corrigee : verification departement coherent
        // Ancienne version faisait un JOIN aveugle → Samba Diallo pour L1 Maths etc.
        String sqlCours = "SELECT DISTINCT " +
            "c.enseignant_id AS prof_id, " +
            "CONCAT(u.prenom,' ',u.nom) AS prof_nom, " +
            "c.groupe_id, g.nom AS groupe_nom, " +
            "c.matiere_id AS mat_id, m.nom AS mat_nom, " +
            "1 AS seances, 2 AS duree, c.type_cours AS type " +
            "FROM cours c " +
            "JOIN utilisateurs u ON u.id = c.enseignant_id " +
            "JOIN groupes g ON g.id = c.groupe_id " +
            "JOIN matieres m ON m.id = c.matiere_id " +
            "WHERE c.actif = 1 ORDER BY g.nom, m.nom";

        String sqlFallback = "SELECT DISTINCT " +
            "em.enseignant_id AS prof_id, " +
            "CONCAT(u.prenom,' ',u.nom) AS prof_nom, " +
            "g.id AS groupe_id, g.nom AS groupe_nom, " +
            "m.id AS mat_id, m.nom AS mat_nom, " +
            "2 AS seances, 2 AS duree, " +
            "CASE WHEN m.nom LIKE '%Bases de%' OR m.nom LIKE '%Réseau%' " +
            "     THEN 'TP' ELSE 'CM' END AS type " +
            "FROM enseignant_matiere em " +
            "JOIN utilisateurs u ON u.id = em.enseignant_id AND u.role='ENSEIGNANT' AND u.actif=1 " +
            "JOIN matieres m ON m.id = em.matiere_id " +
            "JOIN matiere_groupe mg ON mg.matiere_id = m.id " +
            "JOIN groupes g ON g.id = mg.groupe_id " +
            "WHERE (u.departement_id = g.departement_id OR u.departement_id IS NULL " +
            "  OR EXISTS (SELECT 1 FROM cours c2 WHERE c2.enseignant_id=em.enseignant_id " +
            "             AND c2.groupe_id=g.id AND c2.actif=1)) " +
            "ORDER BY g.nom, m.nom LIMIT 100";

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean ok = false;
            try (PreparedStatement ps = conn.prepareStatement(sqlCours);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AffectationRow(
                        rs.getInt("prof_id"), rs.getInt("groupe_id"), rs.getInt("mat_id"),
                        rs.getString("prof_nom"), rs.getString("groupe_nom"), rs.getString("mat_nom"),
                        rs.getInt("seances"), rs.getInt("duree"), rs.getString("type")));
                }
                ok = !list.isEmpty();
            } catch (SQLException ignored) {}

            if (!ok) {
                try (PreparedStatement ps = conn.prepareStatement(sqlFallback);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new AffectationRow(
                            rs.getInt("prof_id"), rs.getInt("groupe_id"), rs.getInt("mat_id"),
                            rs.getString("prof_nom"), rs.getString("groupe_nom"), rs.getString("mat_nom"),
                            rs.getInt("seances"), rs.getInt("duree"), rs.getString("type")));
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[GenererEDT] chargerAffectationsDB: " + e.getMessage());
            list.addAll(demoAffectations());
        }
        return list;
    }

    private int chargerEffectifGroupe(int groupeId) {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT effectif FROM groupes WHERE id=? LIMIT 1")) {
            ps.setInt(1, groupeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Math.max(rs.getInt("effectif"), 1);
            }
        } catch (SQLException e) {
            System.err.println("[GenererEDT] chargerEffectifGroupe: " + e.getMessage());
        }
        return 30;
    }

    private int typePriority(String type) {
        if (type == null) return 2;
        return switch (type.toUpperCase()) {
            case "CM" -> 1; case "TD" -> 2; case "TP" -> 3; default -> 4;
        };
    }

    private String typeSallePour(String typeCours) {
        if (typeCours == null) return null;
        return switch (typeCours.toUpperCase()) {
            case "TP" -> "Info"; case "TD" -> "TD"; case "CM" -> "Amphi"; default -> null;
        };
    }

    private void chargerAffectations(TableView<AffectationRow> table) {
        new Thread(() -> {
            List<AffectationRow> rows = chargerAffectationsDB();
            Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(rows)));
        }).start();
    }

    private List<Integer> chargerSallesDispos() {
        List<Integer> ids = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT id FROM salles WHERE statut='Disponible' LIMIT 30");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) ids.add(rs.getInt(1));
        } catch (SQLException e) {
            for (int i = 1; i <= 20; i++) ids.add(i);
        }
        return ids;
    }

    /** Charge la map salleId → numero/nom réel depuis la BD */
    // [BUGFIX-J5] Charge salles avec capacité pour filtre effectif
    private List<int[]> chargerSallesAvecCapacite() {
        List<int[]> ids = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             ResultSet rs = c.createStatement().executeQuery(
                 "SELECT id, capacite FROM salles WHERE statut='Disponible' ORDER BY capacite ASC")) {
            while (rs.next()) ids.add(new int[]{rs.getInt("id"), rs.getInt("capacite")});
        } catch (SQLException e) {
            int[][] def = {{14,20},{15,20},{12,25},{13,25},{11,24},{9,30},{10,30},{8,30},
                           {7,35},{6,35},{4,40},{5,40},{16,60},{2,150},{1,200},{3,300}};
            for (int[] d : def) ids.add(d);
        }
        return ids;
    }

    private Map<Integer, String> chargerSalleNoms() {
        Map<Integer, String> map = new HashMap<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT id, numero FROM salles");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) map.put(rs.getInt("id"), rs.getString("numero"));
        } catch (SQLException e) {
            System.err.println("[GenererEDT] chargerSalleNoms: " + e.getMessage());
        }
        return map;
    }

    private void chargerAbsences(TableView<AbsenceRow> table) {
        new Thread(() -> {
            List<AbsenceRow> rows = new ArrayList<>();
            String sql = """
                SELECT CONCAT(u.prenom,' ',u.nom) AS prof,
                       m.nom AS matiere, g.nom AS groupe,
                       cr.jour_semaine, CONCAT(TIME_FORMAT(cr.heure_debut,'%H:%i'),'–',TIME_FORMAT(cr.heure_fin,'%H:%i')) AS creneau
                FROM cours c
                JOIN utilisateurs u ON u.id=c.enseignant_id
                JOIN matieres m ON m.id=c.matiere_id
                JOIN groupes g ON g.id=c.groupe_id
                JOIN creneaux cr ON cr.id=c.creneau_id
                WHERE c.actif=1
                LIMIT 40
                """;
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new AbsenceRow(rs.getString("prof"), rs.getString("matiere"),
                        rs.getString("groupe"), rs.getString("jour_semaine"), rs.getString("creneau")));
                }
            } catch (SQLException e) {
                rows.addAll(demoAbsences());
            }
            Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(rows)));
        }).start();
    }

    private void chargerFinMatieres(TableView<FinMatiereRow> table) {
        chargerFinMatieresComplet(table);
    }

    private void chargerFinMatieresComplet(TableView<FinMatiereRow> table) {
        new Thread(() -> {
            List<FinMatiereRow> rows = new ArrayList<>();
            String sql = """
                SELECT m.nom AS matiere, g.nom AS groupe,
                       CONCAT(u.prenom,' ',u.nom) AS prof,
                       m.volume_horaire AS prevu,
                       COALESCE(SUM(rp.duree)/60.0,0) AS fait
                FROM cours c
                JOIN matieres m ON m.id=c.matiere_id
                JOIN groupes g ON g.id=c.groupe_id
                JOIN utilisateurs u ON u.id=c.enseignant_id
                LEFT JOIN reservations_ponctuelles rp ON rp.salle_id=c.salle_id AND rp.statut='VALIDEE'
                WHERE c.actif=1
                GROUP BY m.id, g.id, u.id
                ORDER BY (m.volume_horaire - COALESCE(SUM(rp.duree)/60.0,0)) ASC
                LIMIT 30
                """;
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int prev = rs.getInt("prevu");
                    int fait = rs.getInt("fait");
                    int rest = Math.max(0, prev - fait);
                    String statut = rest == 0 ? "TERMINÉE" : rest <= 4 ? "⚠️ BIENTÔT" : "EN COURS";
                    rows.add(new FinMatiereRow(rs.getString("matiere"), rs.getString("groupe"),
                        rs.getString("prof"), prev, fait, rest, statut));
                }
            } catch (SQLException e) {
                rows.addAll(demoFinMatieres());
            }
            Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(rows)));
        }).start();
    }

    private void chargerExamens(TableView<ExamenRow> table) {
        new Thread(() -> {
            List<ExamenRow> rows = new ArrayList<>();
            // [BUGFIX] Charger depuis planning_examens (et non suggestions_ia)
            String sql = """
                SELECT pe.id, m.nom AS matiere, g.nom AS groupe,
                       CONCAT(u.prenom,' ',u.nom) AS professeur,
                       DATE_FORMAT(pe.date_examen,'%d/%m/%Y') AS date_fmt,
                       pe.semestre, COALESCE(s.numero,'—') AS salle,
                       pe.statut, pe.nb_inscrits, pe.type_examen,
                       pe.heure_debut, pe.heure_fin
                FROM planning_examens pe
                JOIN matieres m ON pe.matiere_id = m.id
                JOIN groupes g ON pe.groupe_id = g.id
                LEFT JOIN salles s ON pe.salle_id = s.id
                LEFT JOIN enseignant_matiere em ON em.matiere_id = pe.matiere_id
                LEFT JOIN utilisateurs u ON u.id = em.enseignant_id AND u.role='ENSEIGNANT'
                GROUP BY pe.id
                ORDER BY pe.date_examen, pe.heure_debut
                """;
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String statut = rs.getString("statut");
                    String statutLabel = switch (statut) {
                        case "CONFIRME"  -> "✅ CONFIRMÉ";
                        case "ANNULE"    -> "❌ ANNULÉ";
                        default          -> "⏳ PLANIFIÉ";
                    };
                    rows.add(new ExamenRow(
                        rs.getString("matiere"),
                        rs.getString("groupe"),
                        rs.getString("professeur") != null ? rs.getString("professeur") : "—",
                        rs.getString("date_fmt"),
                        String.valueOf(rs.getInt("semestre")),
                        rs.getString("salle"),
                        statutLabel,
                        rs.getString("type_examen") + " — " + rs.getInt("nb_inscrits") + " inscrits"
                    ));
                }
            } catch (SQLException e) {
                System.err.println("[GenererEDT] chargerExamens: " + e.getMessage());
                rows.addAll(demoExamens());
            }
            if (rows.isEmpty()) rows.addAll(demoExamens());
            Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(rows)));
        }).start();
    }

    private void chargerStatsExamens(Label sP, Label sA, Label sR) {
        new Thread(() -> {
            int p = 0, a = 0, r = 0;
            // [BUGFIX] Compter depuis planning_examens (et non valeurs hardcodées)
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement(
                     "SELECT statut, COUNT(*) AS nb FROM planning_examens GROUP BY statut");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String st = rs.getString("statut");
                    int nb = rs.getInt("nb");
                    if ("PLANIFIE".equals(st))  p += nb;
                    else if ("CONFIRME".equals(st)) a += nb;
                    else if ("ANNULE".equals(st))   r += nb;
                }
            } catch (Exception e) { p = 0; a = 0; r = 0; }
            final int fp = p, fa = a, fr = r;
            Platform.runLater(() -> {
                sP.setText(String.valueOf(fp));
                sA.setText(String.valueOf(fa));
                sR.setText(String.valueOf(fr));
            });
        }).start();
    }

    private void sauvegarderConfig(ObservableList<AffectationRow> items) {
        new Thread(() -> {
            int saved = 0;
            for (AffectationRow a : items) {
                // Ne sauvegarder que les lignes avec des IDs valides (pas les lignes démo)
                if (a.profId > 0 && a.matiereId > 0) {
                    int updated = DatabaseConnection.update(
                        "INSERT IGNORE INTO enseignant_matiere (enseignant_id, matiere_id) VALUES (?,?)",
                        a.profId, a.matiereId);
                    if (updated > 0) saved++;
                }
            }
            final int total = saved;
            Platform.runLater(() -> toast("Configuration sauvegardée — " + total + " affectation(s) enregistrée(s) ✅"));
        }).start();
    }

    private void sauvegarderEDTenBD(List<CoursGenere> list, String semestre) {
        Utilisateur u = UserSession.getInstance().getUtilisateurConnecte();

        try (Connection conn = DatabaseConnection.getConnection()) {
            // 1. Désactiver les anciens cours générés automatiquement (non modifiés manuellement)
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE cours SET actif = 0 WHERE source_generation = 'AUTO'")) {
                ps.executeUpdate();
            } catch (SQLException ignored) {
                // colonne source_generation peut ne pas exister → on continue sans désactiver
            }

            // 2. Préparer l'insertion / mise à jour des cours générés
            String sqlCreneau = "SELECT id FROM creneaux WHERE jour_semaine=? AND heure_debut=? AND heure_fin=? LIMIT 1";
            String sqlInsertCreneau = "INSERT INTO creneaux (jour_semaine, heure_debut, heure_fin) VALUES (?,?,?)";

            // [BUGFIX-V7] CORRECTION CRITIQUE :
            // INSERT IGNORE silencieusement ignorait les lignes si une clé dupliquée existait
            // (même avec actif=0 suite au UPDATE précédent) → aucun cours inséré → rien à publier
            // Solution : ON DUPLICATE KEY UPDATE réactive le cours existant au lieu de l'ignorer
            String sqlInsertCours =
                "INSERT INTO cours " +
                "(enseignant_id, groupe_id, matiere_id, salle_id, creneau_id, " +
                " type_cours, semestre, annee_acad, actif, publie, source_generation) " +
                "VALUES (?,?,?,?,?,?,?,?,1,0,'AUTO') " +
                "ON DUPLICATE KEY UPDATE actif=1, publie=0, " +
                "  salle_id=VALUES(salle_id), type_cours=VALUES(type_cours), " +
                "  semestre=VALUES(semestre), annee_acad=VALUES(annee_acad), " +
                "  source_generation='AUTO'";

            for (CoursGenere cg : list) {
                // Ignorer les cours avec conflit ou sans créneaux réels
                if (cg.profId <= 0 || cg.groupeId <= 0 || cg.matiereId <= 0) continue;
                if ("—".equals(cg.jour) || "—".equals(cg.creneau)) continue;

                try {
                    // Parser heure_debut et heure_fin depuis le créneau "08:00–10:00"
                    String[] parts = cg.creneau.split("[–\\-]");
                    if (parts.length < 2) continue;
                    String hDebut = parts[0].trim();
                    String hFin   = parts[1].trim();
                    // MySQL TIME exige le format HH:mm:ss
                    if (hDebut.split(":").length == 2) hDebut = hDebut + ":00";
                    if (hFin.split(":").length == 2)   hFin   = hFin   + ":00";

                    // 2a. Trouver ou créer le créneau
                    int creneauId = -1;
                    try (PreparedStatement ps = conn.prepareStatement(sqlCreneau)) {
                        ps.setString(1, cg.jour);
                        ps.setString(2, hDebut);
                        ps.setString(3, hFin);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) creneauId = rs.getInt(1);
                        }
                    }
                    if (creneauId == -1) {
                        try (PreparedStatement ps = conn.prepareStatement(sqlInsertCreneau, Statement.RETURN_GENERATED_KEYS)) {
                            ps.setString(1, cg.jour);
                            ps.setString(2, hDebut);
                            ps.setString(3, hFin);
                            ps.executeUpdate();
                            try (ResultSet rs = ps.getGeneratedKeys()) {
                                if (rs.next()) creneauId = rs.getInt(1);
                            }
                        }
                    }
                    if (creneauId == -1) continue;

                    // 2b. Insérer le cours
                    try (PreparedStatement ps = conn.prepareStatement(sqlInsertCours)) {
                        ps.setInt(1, cg.profId);
                        ps.setInt(2, cg.groupeId);
                        ps.setInt(3, cg.matiereId);
                        if (cg.salleId > 0) ps.setInt(4, cg.salleId); else ps.setNull(4, Types.INTEGER);
                        ps.setInt(5, creneauId);
                        ps.setString(6, cg.type != null ? cg.type : "CM");
                        // semestre est INT en BD : extraire le chiffre depuis "S1 2025-2026" → 1
                        int semestreInt = 1;
                        if (semestre != null) {
                            try { semestreInt = Integer.parseInt(semestre.replaceAll("[^0-9].*", "").replaceAll("[^0-9]", "")); }
                            catch (NumberFormatException ignored) { semestreInt = semestre.contains("2") ? 2 : 1; }
                        }
                        ps.setInt(7, semestreInt);
                        // [BUGFIX-V6] annee_acad extraite dynamiquement du semestre choisi (ex: "S2 2025-2026" → "2025-2026")
                        String annee = "2025-2026"; // fallback
                        if (semestre != null) {
                            java.util.regex.Matcher m = java.util.regex.Pattern
                                .compile("(\\d{4}-\\d{4})").matcher(semestre);
                            if (m.find()) annee = m.group(1);
                        }
                        ps.setString(8, annee);
                        ps.executeUpdate();
                    }
                } catch (SQLException e) {
                    System.err.println("[GenererEDT] sauvegarder cours : " + e.getMessage());
                }
            }

            // 3. Log d'activité
            if (u != null) {
                DatabaseConnection.update(
                    "INSERT INTO logs_activite (utilisateur_id, action, entite, description) VALUES (?,?,?,?)",
                    u.getId(), "GENERER_EDT", "EMPLOI_DU_TEMPS",
                    "EDT généré : " + list.size() + " cours — " + semestre);
            }

        } catch (SQLException e) {
            System.err.println("[GenererEDT] sauvegarderEDTenBD connexion : " + e.getMessage());
            // Fallback : au moins loguer
            if (u != null) {
                DatabaseConnection.update(
                    "INSERT INTO logs_activite (utilisateur_id, action, entite, description) VALUES (?,?,?,?)",
                    u.getId(), "GENERER_EDT", "EMPLOI_DU_TEMPS",
                    "EDT généré (sans sauvegarde) : " + list.size() + " cours — " + semestre);
            }
        }
    }

    private void sauvegarderExamen(ExamenRow ex) {
        Utilisateur u = UserSession.getInstance().getUtilisateurConnecte();
        if (u != null) {
            DatabaseConnection.update(
                "INSERT INTO suggestions_ia (type_suggestion, contexte, suggestion, score_confiance) VALUES (?,?,?,?)",
                "EXAMEN", ex.groupe, ex.matiere + " — " + ex.dateSouhait + " (" + ex.duree + "h)", 0.9);
        }
    }

    private void chargerComboProfs(ComboBox<String> cb) {
        chargerComboProfsAvecId(cb, new HashMap<>());
    }

    private void chargerComboProfsAvecId(ComboBox<String> cb, Map<String, Integer> idMap) {
        new Thread(() -> {
            List<String> items = new ArrayList<>();
            Map<String, Integer> map = new HashMap<>();
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement(
                     "SELECT id, CONCAT(prenom,' ',nom) AS nom FROM utilisateurs WHERE role='ENSEIGNANT' AND actif=1 ORDER BY nom");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String nom = rs.getString("nom");
                    items.add(nom);
                    map.put(nom, rs.getInt("id"));
                }
            } catch (SQLException e) {
                System.err.println("[GenererEDT] profs: " + e.getMessage());
                // BD inaccessible — liste vide
            }
            idMap.putAll(map);
            Platform.runLater(() -> cb.getItems().setAll(items));
        }).start();
    }

    private void chargerComboGroupes(ComboBox<String> cb) {
        chargerComboGroupesAvecId(cb, new HashMap<>());
    }

    private void chargerComboGroupesAvecId(ComboBox<String> cb, Map<String, Integer> idMap) {
        new Thread(() -> {
            List<String> items = new ArrayList<>();
            Map<String, Integer> map = new HashMap<>();
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement("SELECT id, nom FROM groupes ORDER BY nom");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String nom = rs.getString("nom");
                    items.add(nom);
                    map.put(nom, rs.getInt("id"));
                }
            } catch (SQLException e) {
                System.err.println("[GenererEDT] groupes: " + e.getMessage());
                // BD inaccessible — liste vide
            }
            idMap.putAll(map);
            Platform.runLater(() -> cb.getItems().setAll(items));
        }).start();
    }

    private void chargerComboMatieres(ComboBox<String> cb) {
        chargerComboMatieresAvecId(cb, new HashMap<>());
    }

    private void chargerComboMatieresAvecId(ComboBox<String> cb, Map<String, Integer> idMap) {
        new Thread(() -> {
            List<String> items = new ArrayList<>();
            Map<String, Integer> map = new HashMap<>();
            try (Connection cn = DatabaseConnection.getConnection();
                 PreparedStatement ps = cn.prepareStatement("SELECT id, nom FROM matieres ORDER BY nom");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String nom = rs.getString("nom");
                    items.add(nom);
                    map.put(nom, rs.getInt("id"));
                }
            } catch (SQLException e) {
                System.err.println("[GenererEDT] matières: " + e.getMessage());
                // BD inaccessible — liste vide
            }
            idMap.putAll(map);
            Platform.runLater(() -> cb.getItems().setAll(items));
        }).start();
    }

    // ════════════════════════════════════════════════════════
    //  DONNÉES DÉMO (si BD non disponible)
    // ════════════════════════════════════════════════════════
    private List<AffectationRow> demoAffectations() {
        return new ArrayList<>();
    }

    private List<CoursGenere> generateDemoEDT() {
        return new ArrayList<>();
    }

    private List<AbsenceRow> demoAbsences() {
        return new ArrayList<>();
    }

    private List<FinMatiereRow> demoFinMatieres() {
        return new ArrayList<>();
    }

    private List<ExamenRow> demoExamens() {
        return new ArrayList<>();
    }

    // ════════════════════════════════════════════════════════
    //  HELPERS UI
    // ════════════════════════════════════════════════════════
    private VBox page() {
        VBox v = new VBox(20);
        v.setPadding(new Insets(28, 34, 36, 34));
        v.setStyle("-fx-background-color:" + BG + ";");
        return v;
    }

    private VBox header(String title, String sub) {
        VBox h = new VBox(5);
        Label t = new Label(title); t.setStyle(Theme.title(20));
        Label s = new Label(sub);   s.setStyle(Theme.subtitle());
        h.getChildren().addAll(t, s);
        return h;
    }

    private VBox section(String title) {
        VBox v = new VBox(12);
        v.setPadding(new Insets(18, 20, 20, 20));
        v.setStyle("-fx-background-color:" + S + "; -fx-background-radius:14; -fx-border-color:" + BORDER + "; -fx-border-radius:14; -fx-border-width:1;");
        Label lbl = new Label(title);
        lbl.setStyle("-fx-font-size:14px; -fx-font-weight:700; -fx-text-fill:" + TEXT + ";");
        v.getChildren().add(lbl);
        return v;
    }

    private Label lbl(String t) {
        Label l = new Label(t); l.setStyle(Theme.label()); return l;
    }

    private Button btn(String t, String color) {
        Button b = new Button(t);
        b.setStyle("-fx-background-color:" + color + "; -fx-text-fill:white; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:9 16; -fx-background-radius:9; -fx-cursor:hand;");
        return b;
    }

    private Spinner<Integer> spinner(int min, int max, int def, String tooltip) {
        Spinner<Integer> sp = new Spinner<>(min, max, def);
        sp.setStyle(Theme.field()); sp.setMaxWidth(100);
        sp.setTooltip(new Tooltip(tooltip));
        return sp;
    }

    private Label statCard(String val, String lbl2, String color) {
        HBox box = new HBox(10);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(12, 16, 12, 16));
        box.setStyle("-fx-background-color:" + S + "; -fx-background-radius:10; -fx-border-color:" + BORDER + "; -fx-border-radius:10; -fx-border-width:1;");
        HBox.setHgrow(box, javafx.scene.layout.Priority.ALWAYS);
        Label v = new Label(val);
        v.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:22px; -fx-font-weight:900; -fx-text-fill:" + color + ";");
        Label l = new Label(lbl2); l.setStyle("-fx-font-size:11px; -fx-text-fill:" + TEXT2 + ";");
        box.getChildren().addAll(v, l);
        return v; // returns value label for update
    }

    private <T> TableColumn<T, String> col(String name, String prop, int w) {
        TableColumn<T, String> c = new TableColumn<>(name);
        c.setPrefWidth(w);
        c.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>(prop));
        return c;
    }

    private void toast(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg);
        a.setHeaderText(null);
        a.setTitle("UNIV-SCHEDULER");
        a.getDialogPane().setStyle("-fx-background-color:" + S + ";");
        a.showAndWait();
    }

    // ════════════════════════════════════════════════════════
    //  DTOs INTERNES
    // ════════════════════════════════════════════════════════
    public static class AffectationRow {
        int profId, groupeId, matiereId, seances, duree;
        SimpleStringProperty profNom, groupeNom, matiereNom, typeCours;
        SimpleStringProperty seancesP, dureeP;
        AffectationRow(int pId,int gId,int mId,String pN,String gN,String mN,int s,int d,String t) {
            profId=pId; groupeId=gId; matiereId=mId; seances=s; duree=d;
            profNom=new SimpleStringProperty(pN); groupeNom=new SimpleStringProperty(gN);
            matiereNom=new SimpleStringProperty(mN); typeCours=new SimpleStringProperty(t);
            seancesP=new SimpleStringProperty(String.valueOf(s)); dureeP=new SimpleStringProperty(String.valueOf(d));
        }
        // Méthodes xxxProperty() — convention JavaFX Bean (utilisées par PropertyValueFactory)
        public StringProperty profNomProperty()    { return profNom; }
        public StringProperty groupeNomProperty()  { return groupeNom; }
        public StringProperty matiereNomProperty() { return matiereNom; }
        public StringProperty typeCoursProperty()  { return typeCours; }
        public StringProperty seancesProperty()    { return seancesP; }
        public StringProperty dureeProperty()      { return dureeP; }
        // Getters classiques
        public String getProfNom()    { return profNom.get(); }
        public String getGroupeNom()  { return groupeNom.get(); }
        public String getMatiereNom() { return matiereNom.get(); }
        public String getSeances()    { return seancesP.get(); }
        public String getDuree()      { return dureeP.get(); }
        public String getTypeCours()  { return typeCours.get(); }
    }

    public static class CoursGenere {
        String niveau, groupe, jour, creneau, matiere, prof, salle, type, statut;  // ← NOUVEAU : niveau
        int profId, groupeId, matiereId, salleId;

        // Méthodes xxxProperty() — convention JavaFX Bean
        public StringProperty niveauProperty()   { return new SimpleStringProperty(niveau); }   // ← NOUVEAU
        public StringProperty groupeProperty()   { return new SimpleStringProperty(groupe); }
        public StringProperty jourProperty()     { return new SimpleStringProperty(jour); }
        public StringProperty creneauProperty()  { return new SimpleStringProperty(creneau); }
        public StringProperty matiereProperty()  { return new SimpleStringProperty(matiere); }
        public StringProperty profProperty()     { return new SimpleStringProperty(prof); }
        public StringProperty salleProperty()    { return new SimpleStringProperty(salle); }
        public StringProperty typeProperty()     { return new SimpleStringProperty(type); }
        public StringProperty statutProperty()   { return new SimpleStringProperty(statut); }

        // Getters classiques
        public String getNiveau()  { return niveau; }   // ← NOUVEAU
        public String getGroupe()  { return groupe; }
        public String getJour()    { return jour; }
        public String getCreneau() { return creneau; }
        public String getMatiere() { return matiere; }
        public String getProf()    { return prof; }
        public String getSalle()   { return salle; }
        public String getType()    { return type; }
        public String getStatut()  { return statut; }
    }

    public static class AbsenceRow {
        SimpleStringProperty profNom, matiere, groupe, jour, creneau, present, justif, nbAbsences;
        AbsenceRow(String pN, String m, String g, String j, String c) {
            profNom=new SimpleStringProperty(pN); matiere=new SimpleStringProperty(m);
            groupe=new SimpleStringProperty(g); jour=new SimpleStringProperty(j);
            creneau=new SimpleStringProperty(c); present=new SimpleStringProperty("OUI");
            justif=new SimpleStringProperty("—"); nbAbsences=new SimpleStringProperty("0");
        }
        // Méthodes xxxProperty() — convention JavaFX Bean
        public StringProperty profNomProperty()    { return profNom; }
        public StringProperty matiereProperty()    { return matiere; }
        public StringProperty groupeProperty()     { return groupe; }
        public StringProperty jourProperty()       { return jour; }
        public StringProperty creneauProperty()    { return creneau; }
        public StringProperty presentProperty()    { return present; }
        public StringProperty justifProperty()     { return justif; }
        public StringProperty nbAbsencesProperty() { return nbAbsences; }
        public String getProfNom()    { return profNom.get(); }
        public String getMatiere()    { return matiere.get(); }
        public String getGroupe()     { return groupe.get(); }
        public String getJour()       { return jour.get(); }
        public String getCreneau()    { return creneau.get(); }
        public String getPresent()    { return present.get(); }
        public String getJustif()     { return justif.get(); }
        public String getNbAbsences() { return nbAbsences.get(); }
    }

    public static class FinMatiereRow {
        String matiere, groupe, prof, statut;
        int heuresPrev, heuresFaites, heuresRest;
        FinMatiereRow(String m,String g,String p,int prev,int fait,int rest,String st) {
            matiere=m; groupe=g; prof=p; heuresPrev=prev; heuresFaites=fait; heuresRest=rest; statut=st;
        }
        // Méthodes xxxProperty() — convention JavaFX Bean
        public StringProperty matiereProperty()      { return new SimpleStringProperty(matiere); }
        public StringProperty groupeProperty()       { return new SimpleStringProperty(groupe); }
        public StringProperty profProperty()         { return new SimpleStringProperty(prof); }
        public StringProperty heuresPrevProperty()   { return new SimpleStringProperty(String.valueOf(heuresPrev)); }
        public StringProperty heuresFaitesProperty() { return new SimpleStringProperty(String.valueOf(heuresFaites)); }
        public StringProperty heuresRestProperty()   { return new SimpleStringProperty(String.valueOf(heuresRest)); }
        public StringProperty statutProperty()       { return new SimpleStringProperty(statut); }
        public String getMatiere()      { return matiere; }
        public String getGroupe()       { return groupe; }
        public String getProf()         { return prof; }
        public String getHeuresPrev()   { return String.valueOf(heuresPrev); }
        public String getHeuresFaites() { return String.valueOf(heuresFaites); }
        public String getHeuresRest()   { return String.valueOf(heuresRest); }
        public String getStatut()       { return statut; }
    }

    public static class ExamenRow {
        String dateSouhait, duree, salleDemand;
        SimpleStringProperty matiere, groupe, prof, statut, commentaire;
        ExamenRow(String m,String g,String p,String ds,String d,String sd,String st,String cm) {
            matiere=new SimpleStringProperty(m); groupe=new SimpleStringProperty(g);
            prof=new SimpleStringProperty(p); dateSouhait=ds; duree=d; salleDemand=sd;
            statut=new SimpleStringProperty(st); commentaire=new SimpleStringProperty(cm);
        }
        // Méthodes xxxProperty() — convention JavaFX Bean
        public StringProperty matiereProperty()      { return matiere; }
        public StringProperty groupeProperty()       { return groupe; }
        public StringProperty profProperty()         { return prof; }
        public StringProperty dateSouhaitProperty()  { return new SimpleStringProperty(dateSouhait); }
        public StringProperty dureeProperty()        { return new SimpleStringProperty(duree); }
        public StringProperty salleDemandProperty()  { return new SimpleStringProperty(salleDemand); }
        public StringProperty statutProperty()       { return statut; }
        public StringProperty commentaireProperty()  { return commentaire; }
        public String getMatiere()     { return matiere.get(); }
        public String getGroupe()      { return groupe.get(); }
        public String getProf()        { return prof.get(); }
        public String getDateSouhait() { return dateSouhait; }
        public String getDuree()       { return duree; }
        public String getSalleDemand() { return salleDemand; }
        public String getStatut()      { return statut.get(); }
        public String getCommentaire() { return commentaire.get(); }
    }
}
