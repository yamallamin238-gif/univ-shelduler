package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import com.univ.univscheduler.ia.IASchedulerEngine;
import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class HelloApplication extends Application {

    Stage primaryStage;
    private GlobalSearchOverlay searchOverlay;
    private GlobalSearch globalSearch;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        stage.setMinWidth(1100);
        stage.setMinHeight(680);
        stage.setTitle("UNIV-SCHEDULER — Université Iba Der Thiam de Thiès");
        // Arrêter le polling proprement à la fermeture de l'application
        stage.setOnCloseRequest(e -> { NotificationService.stopPolling(); PresenceTracker.stopPresence(); });
        ThemeManager.getInstance();
        globalSearch = new GlobalSearch(this);
        afficherLogin();
    }

    // ════ LOGIN ════
    void afficherLogin() {
        new LoginPage(this, primaryStage).show();
    }

    @SuppressWarnings("unused")
    private void afficherLoginLegacy() {
        Pane bg = new Pane();
        bg.setStyle("-fx-background-color:" + Theme.BG + ";");
        Circle c1 = makeGlow(260, 200, 200, Theme.ACCENT);
        Circle c2 = makeGlow(950, 520, 160, Theme.ACCENT4);
        Circle c3 = makeGlow(80, 650, 120, Theme.ACCENT2);
        bg.getChildren().addAll(c1, c2, c3);
        animateFloat(c1, -25, 25);
        animateFloat(c2, 18, -18);
        animateFloat(c3, -12, 28);

        VBox card = new VBox(18);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(44, 50, 44, 50));
        card.setMaxWidth(510);
        card.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:22; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:22; -fx-border-width:1; -fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),50,0,0,16);");

        Label ico = new Label("🎓");
        ico.setStyle("-fx-font-size:52px;");
        Label titre = new Label("UNIV-SCHEDULER");
        titre.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:28px; -fx-font-weight:900; -fx-text-fill:" + Theme.TEXT + ";");
        Label univ = new Label("Université Iba Der Thiam de Thiès");
        univ.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-weight:600;");
        Label tag = new Label("Gestion Intelligente des Salles & Emplois du Temps");
        tag.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        Label iaBadge = new Label("✨ Propulsé par UNIV-AI");
        iaBadge.setStyle("-fx-background-color:linear-gradient(to right,rgba(61,126,255,0.2),rgba(192,132,252,0.2)); -fx-text-fill:" + Theme.ACCENT4 + "; -fx-font-size:10px; -fx-font-weight:700; -fx-padding:4 14; -fx-background-radius:20; -fx-border-color:rgba(192,132,252,0.3); -fx-border-radius:20; -fx-border-width:1;");
        VBox hdr = new VBox(5);
        hdr.setAlignment(Pos.CENTER);
        hdr.getChildren().addAll(ico, titre, univ, tag, iaBadge);

        Region sep = new Region();
        sep.setMinHeight(1);
        sep.setStyle("-fx-background-color:" + Theme.BORDER + ";");

        Label demoLbl = new Label("CONNEXION RAPIDE");
        demoLbl.setStyle("-fx-font-size:9px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT3 + ";");

        TextField champEmail = new TextField();
        champEmail.setPromptText("Adresse email");
        Theme.applyFieldFocus(champEmail);
        champEmail.setMaxWidth(Double.MAX_VALUE);
        PasswordField champMdp = new PasswordField();
        champMdp.setPromptText("Mot de passe");
        Theme.applyFieldFocus(champMdp);
        champMdp.setMaxWidth(Double.MAX_VALUE);

        HBox demoBtns = new HBox(8);
        demoBtns.setAlignment(Pos.CENTER);
        String[][] comptes = {
                {"admin@uidt.sn",       "admin123","🛡️ Admin"},
                {"gestionnaire@uidt.sn","gest123", "⚙️ Gest."},
                {"prof@uidt.sn",        "prof123", "👨‍🏫 Prof"},
                {"awa.diop@etud.uidt.sn","123",    "🎓 Étudiant"},
        };
        String dSn = "-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-size:11px; -fx-font-weight:600; -fx-padding:6 11; -fx-background-radius:9; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:9; -fx-border-width:1; -fx-cursor:hand;";
        String dSh = "-fx-background-color:rgba(61,126,255,0.18); -fx-text-fill:" + Theme.ACCENT + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:6 11; -fx-background-radius:9; -fx-border-color:rgba(61,126,255,0.5); -fx-border-radius:9; -fx-border-width:1; -fx-cursor:hand;";
        for (String[] compte : comptes) {
            Button b = new Button(compte[2]);
            b.setStyle(dSn);
            b.setOnMouseEntered(e -> b.setStyle(dSh));
            b.setOnMouseExited(e -> b.setStyle(dSn));
            final String em = compte[0], pw = compte[1];
            b.setOnAction(e -> { champEmail.setText(em); champMdp.setText(pw); });
            demoBtns.getChildren().add(b);
        }

        Label lblE = new Label("EMAIL");
        lblE.setStyle(Theme.label());
        Label lblP = new Label("MOT DE PASSE");
        lblP.setStyle(Theme.label());

        Button btnLogin = new Button("Se connecter  →");
        btnLogin.setMaxWidth(Double.MAX_VALUE);
        btnLogin.setStyle(Theme.btnPrimary() + " -fx-font-size:14px; -fx-padding:13;");
        btnLogin.setOnMouseEntered(e -> btnLogin.setStyle(Theme.btnPrimaryHover() + " -fx-font-size:14px; -fx-padding:13;"));
        btnLogin.setOnMouseExited(e -> btnLogin.setStyle(Theme.btnPrimary() + " -fx-font-size:14px; -fx-padding:13;"));

        Label errLabel = new Label("");
        errLabel.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.RED + "; -fx-font-weight:600;");
        ProgressIndicator loader = new ProgressIndicator();
        loader.setStyle("-fx-progress-color:" + Theme.ACCENT + ";");
        loader.setPrefSize(22, 22);
        loader.setVisible(false);

        Runnable doLogin = () -> {
            String em = champEmail.getText().trim();
            String pw = champMdp.getText();
            if (em.isEmpty() || pw.isEmpty()) { errLabel.setText("⚠️ Remplissez tous les champs"); return; }
            loader.setVisible(true); btnLogin.setDisable(true); errLabel.setText("");
            new Thread(() -> {
                Utilisateur user = verifierConnexion(em, pw);
                Platform.runLater(() -> {
                    loader.setVisible(false); btnLogin.setDisable(false);
                    if (user != null) {
                        UserSession.getInstance().setUtilisateurConnecte(user);
                        logConnexion(user.getId());
                        afficherDashboard();
                    } else {
                        errLabel.setText("❌ Email ou mot de passe incorrect");
                        shake(card);
                    }
                });
            }).start();
        };
        btnLogin.setOnAction(e -> doLogin.run());
        champMdp.setOnAction(e -> doLogin.run());

        HBox btnRow = new HBox(10, btnLogin, loader);
        btnRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(btnLogin, Priority.ALWAYS);

        card.getChildren().addAll(hdr, sep, demoLbl, demoBtns, lblE, champEmail, lblP, champMdp, btnRow, errLabel);
        card.setOpacity(0); card.setTranslateY(30);
        FadeTransition ft = new FadeTransition(Duration.millis(600), card); ft.setToValue(1);
        TranslateTransition tt = new TranslateTransition(Duration.millis(600), card); tt.setToY(0);
        tt.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(ft, tt).play();

        StackPane root = new StackPane(bg, card);
        primaryStage.setScene(new Scene(root, 1250, 800));
        primaryStage.show();
    }

    // ════ DASHBOARD ════
    void afficherDashboard() {
        Utilisateur user = UserSession.getInstance().getUtilisateurConnecte();
        if (user == null) { afficherLogin(); return; }

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color:" + Theme.BG + ";");
        ScrollPane contentScroll = new ScrollPane();
        contentScroll.setStyle(Theme.scrollPane()); contentScroll.setFitToWidth(true);
        VBox mainVBox = new VBox(0);
        mainVBox.setStyle("-fx-background-color:" + Theme.BG + ";");
        mainVBox.getChildren().addAll(buildTopbar(user, contentScroll), contentScroll);
        VBox.setVgrow(contentScroll, Priority.ALWAYS);
        setContent(contentScroll, buildDashboardContent(user));
        root.setLeft(buildSidebar(user, contentScroll));
        root.setCenter(mainVBox);
        root.setOpacity(0);

        // Initialiser la recherche globale avec navigation fonctionnelle
        searchOverlay = new GlobalSearchOverlay(primaryStage).onNavigate(action -> {
            switch (action) {
                case "cours"        -> setContent(contentScroll, new MonEmploiDuTempsPage(this).build());
                case "salles"       -> setContent(contentScroll, new SallesPage(this).build());
                case "utilisateurs" -> { if (user.isAdmin()) setContent(contentScroll, new UsersPage(this).build()); }
                case "reservations" -> setContent(contentScroll, new ReservationPage(this).build(null));
                default             -> setContent(contentScroll, buildDashboardContent(user));
            }
        });
        // Brancher le même callback sur globalSearch (Spotlight alternatif)
        globalSearch.onNavigate(action -> {
            switch (action) {
                case "cours"        -> setContent(contentScroll, new MonEmploiDuTempsPage(this).build());
                case "salles"       -> setContent(contentScroll, new SallesPage(this).build());
                case "utilisateurs" -> { if (user.isAdmin()) setContent(contentScroll, new UsersPage(this).build()); }
                case "reservations" -> setContent(contentScroll, new ReservationPage(this).build(null));
                default             -> setContent(contentScroll, buildDashboardContent(user));
            }
        });

        Scene dashScene = new Scene(root, 1350, 820);
        // Ctrl+K → Recherche globale (searchOverlay en priorité, globalSearch en fallback)
        dashScene.setOnKeyPressed(e -> {
            if (e.isControlDown() && e.getCode() == javafx.scene.input.KeyCode.K) {
                searchOverlay.show();
            }
        });
        primaryStage.setScene(dashScene);
        primaryStage.show();
        FadeTransition fd = new FadeTransition(Duration.millis(350), root);
        fd.setToValue(1); fd.play();
    }

    // ════ TOPBAR ════
    private HBox buildTopbar(Utilisateur user, ScrollPane contentScroll) {
        HBox bar = new HBox(14);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 24, 0, 24));
        bar.setMinHeight(62);
        bar.setStyle(Theme.topbar());

        Label title = new Label("Tableau de bord");
        title.setStyle(Theme.topbarTitle());
        HBox.setHgrow(title, Priority.ALWAYS);

        HBox live = new HBox(7);
        live.setAlignment(Pos.CENTER);
        live.setStyle("-fx-background-color:rgba(0,200,150,0.1); -fx-background-radius:20; -fx-border-color:rgba(0,200,150,0.3); -fx-border-radius:20; -fx-border-width:1; -fx-padding:5 14;");
        Label ld = new Label("●");
        ld.setStyle("-fx-font-size:8px; -fx-text-fill:" + Theme.GREEN + ";");
        FadeTransition lp = new FadeTransition(Duration.millis(1200), ld);
        lp.setFromValue(0.4); lp.setToValue(1); lp.setCycleCount(Timeline.INDEFINITE); lp.setAutoReverse(true); lp.play();
        Label liveText = new Label("En direct");
        liveText.setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + Theme.GREEN + ";");
        live.getChildren().addAll(ld, liveText);

        Label dateLbl = new Label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", Locale.FRENCH)));
        dateLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");

        // Bouton thème
        String tIcon  = ThemeManager.getInstance().isDark() ? "☀️  Mode clair" : "🌙  Mode sombre";
        Button btnTheme = new Button(tIcon);
        String tSn = "-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT + "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:6 14; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:20; -fx-border-width:1;";
        btnTheme.setStyle(tSn);
        btnTheme.setOnMouseEntered(e -> btnTheme.setStyle(tSn + "-fx-border-color:" + Theme.ACCENT + ";"));
        btnTheme.setOnMouseExited(e -> btnTheme.setStyle(tSn));
        btnTheme.setOnAction(e -> { ThemeManager.getInstance().toggle(); afficherDashboard(); });

        // Bouton personnalisation palette
        Button btnPalette = new Button("🎨");
        btnPalette.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT + "; -fx-font-size:16px; -fx-padding:5 11; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:20; -fx-border-width:1;");
        btnPalette.setOnMouseEntered(e -> btnPalette.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.ACCENT + "; -fx-font-size:16px; -fx-padding:5 11; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + Theme.ACCENT + "; -fx-border-radius:20; -fx-border-width:1;"));
        btnPalette.setOnMouseExited(e -> btnPalette.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT + "; -fx-font-size:16px; -fx-padding:5 11; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:20; -fx-border-width:1;"));
        btnPalette.setTooltip(new Tooltip("Personnaliser le thème"));
        btnPalette.setOnAction(e -> ThemeCustomizerDialog.show(this::afficherDashboard));

        // Bouton Recherche globale (Ctrl+K)
        Button btnSearch = new Button("🔍  Ctrl+K");
        btnSearch.setStyle("-fx-background-color:rgba(61,126,255,0.1); -fx-text-fill:" + Theme.ACCENT + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:6 14; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:rgba(61,126,255,0.3); -fx-border-radius:20; -fx-border-width:1;");
        btnSearch.setOnAction(e -> { if (searchOverlay != null) searchOverlay.show(); });

        // Clochette notifications avec badge + navigation au clic
        HBox bell = new NotificationBell(user.getId())
            .onNavigate(() -> setContent(contentScroll, (Pane) new NotificationsPage(user).build()))
            .build();

        Button aiBtn = new Button("🤖 UNIV-AI");
        aiBtn.setStyle("-fx-background-color:linear-gradient(to right,rgba(61,126,255,0.2),rgba(192,132,252,0.2)); -fx-text-fill:" + Theme.ACCENT4 + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:7 14; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:rgba(192,132,252,0.3); -fx-border-radius:20; -fx-border-width:1;");
        aiBtn.setOnAction(e -> setContent(contentScroll, new ChatbotIAPage().build()));

        Button pdfBtn = new Button("📄 Export PDF");
        pdfBtn.setStyle("-fx-background-color:rgba(255,107,53,0.15); -fx-text-fill:" + Theme.ACCENT3 + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:7 14; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:rgba(255,107,53,0.3); -fx-border-radius:20; -fx-border-width:1;");
        pdfBtn.setOnAction(e -> PDFExportService.exportEmploiDuTemps(user, java.time.LocalDate.now(), primaryStage));

        Button searchBtn = new Button("🔍  Ctrl+K");
        searchBtn.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT3 +
            "; -fx-font-size:11px; -fx-padding:6 14; -fx-background-radius:20; -fx-cursor:hand;" +
            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:20; -fx-border-width:1;");
        searchBtn.setOnAction(e -> globalSearch.show());
        searchBtn.setOnMouseEntered(e -> searchBtn.setStyle("-fx-background-color:" + Theme.SURFACE2 +
            "; -fx-text-fill:" + Theme.TEXT + "; -fx-font-size:11px; -fx-padding:6 14;" +
            "-fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + Theme.ACCENT +
            "; -fx-border-radius:20; -fx-border-width:1;"));
        searchBtn.setOnMouseExited(e -> searchBtn.setStyle("-fx-background-color:" + Theme.SURFACE2 +
            "; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-size:11px; -fx-padding:6 14;" +
            "-fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + Theme.BORDER +
            "; -fx-border-radius:20; -fx-border-width:1;"));
        bar.getChildren().addAll(title, live, dateLbl, searchBtn, pdfBtn, btnTheme, bell, aiBtn);

        // Démarrer le polling global dès l'ouverture de session
        NotificationService.startPolling(user.getId());
        // Présence collaborative
        PresenceTracker.startPresence(user.getId(), "consulte le tableau de bord");
        // Widget présence dans la topbar
        HBox presenceWidget = PresenceTracker.buildPresenceWidget(user.getId());
        bar.getChildren().add(2, presenceWidget); // après 'live'
        return bar;
    }

    // ════ SIDEBAR ════
    private VBox buildSidebar(Utilisateur user, ScrollPane contentScroll) {
        VBox sidebar = new VBox(0);
        sidebar.setMinWidth(256); sidebar.setMaxWidth(256);
        sidebar.setStyle(Theme.sidebar());

        // Brand
        Label ic = new Label("🎓");
        ic.setStyle("-fx-background-color:linear-gradient(to bottom right," + Theme.ACCENT + "," + Theme.ACCENT2 + "); -fx-background-radius:12; -fx-font-size:20px; -fx-padding:9 11;");
        Label brandName = new Label("UNIV-SCHEDULER");
        brandName.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:13px; -fx-font-weight:900; -fx-text-fill:" + Theme.TEXT + ";");
        Label brandSub = new Label("U.I.D.T — Thiès");
        brandSub.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-weight:600;");
        VBox brandText = new VBox(2);
        brandText.getChildren().addAll(brandName, brandSub);
        HBox brandRow = new HBox(12);
        brandRow.setAlignment(Pos.CENTER_LEFT);
        brandRow.getChildren().addAll(ic, brandText);
        VBox brand = new VBox(4);
        brand.setPadding(new Insets(20, 18, 16, 18));
        brand.setStyle("-fx-border-color:transparent transparent " + Theme.BORDER + " transparent; -fx-border-width:0 0 1 0;");
        brand.getChildren().add(brandRow);

        ScrollPane ns = new ScrollPane();
        ns.setStyle(Theme.scrollPane()); ns.setFitToWidth(true);
        VBox.setVgrow(ns, Priority.ALWAYS);
        VBox nav = new VBox(2);
        nav.setPadding(new Insets(12, 10, 12, 10));

        Button bDash   = nb("⚡  Tableau de bord");
        Button bEmploi = nb("📅  Emploi du temps");
        Button bChat   = nb("🤖  Assistant UNIV-AI");
        Button bNotif  = nb("🔔  Notifications");
        Button bAnnonces   = nb("📢  Annonces");
        Button bExamens    = nb("📝  Planning Examens");
        Button bMaintenance= nb("🔧  Maintenance Salles");
        bDash.setStyle(Theme.navItemActive());
        navSection(nav, "PRINCIPAL");
        nav.getChildren().add(bDash);

        Button bSalles=null, bRech=null, bReserver=null, bPending=null;
        Button bGenerer=null, bConflits=null, bHistorique=null;
        Button bUsers=null, bStats=null;

        if (user.isEtudiant()) {
            navSection(nav, "MON ESPACE");
            nav.getChildren().add(bEmploi);
            bRech = nb("🔍  Chercher une salle");
            nav.getChildren().add(bRech);
            navSection(nav, "UNIVERSITÉ");
            nav.getChildren().addAll(bAnnonces, bExamens);
            navSection(nav, "ASSISTANT IA");
            nav.getChildren().add(bChat);
            navSection(nav, "NOTIFICATIONS");
            nav.getChildren().add(bNotif);
            // Panneau MA CLASSE
            if (user.getNiveau() != null || user.getGroupeNom() != null) {
                navSection(nav, "MA CLASSE");
                VBox infoBox = new VBox(5);
                infoBox.setPadding(new Insets(8, 12, 8, 12));
                infoBox.setStyle("-fx-background-color:rgba(61,126,255,0.07); -fx-background-radius:10; -fx-border-color:rgba(61,126,255,0.15); -fx-border-radius:10; -fx-border-width:1;");
                if (user.getNiveau() != null) {
                    Label niv = new Label("📊 " + Theme.niveauLabel(user.getNiveau()));
                    niv.setStyle("-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + Theme.niveauColor(user.getNiveau()) + ";");
                    infoBox.getChildren().add(niv);
                }
                if (user.getGroupeNom() != null) {
                    Label grp = new Label("👥 " + user.getGroupeNom());
                    grp.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT2 + ";");
                    infoBox.getChildren().add(grp);
                }
                if (user.getDepartement() != null) {
                    Label dep = new Label("🏛️ " + user.getDepartement());
                    dep.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
                    infoBox.getChildren().add(dep);
                }
                nav.getChildren().add(infoBox);
            }
        } else if (user.isEnseignant()) {
            navSection(nav, "MON ESPACE");
            nav.getChildren().add(bEmploi);
            bReserver = nb("📌  Réserver une salle");
            bRech     = nb("🔍  Recherche intelligente");
            bSalles   = nb("🏛️  Salles disponibles");
            nav.getChildren().addAll(bReserver, bRech, bSalles);
            navSection(nav, "UNIVERSITÉ");
            nav.getChildren().addAll(bAnnonces, bExamens, bMaintenance);
            navSection(nav, "ASSISTANT IA"); nav.getChildren().add(bChat);
            navSection(nav, "NOTIFICATIONS"); nav.getChildren().add(bNotif);
        } else if (user.isGestionnaire()) {
            navSection(nav, "PLANNING"); nav.getChildren().add(bEmploi);
            bSalles = nb("🏛️  Salles & Réservations");
            bRech   = nb("🔍  Recherche intelligente");
            nav.getChildren().addAll(bSalles, bRech);
            navSection(nav, "GESTION");
            bReserver   = nb("📌  Nouvelle réservation");
            bPending    = nb("⏳  Réservations en attente");
            bGenerer    = nb("🔧  Générer emploi du temps");
            bConflits   = nb("⚠️  Conflits détectés");
            bHistorique = nb("🕐  Historique");
            nav.getChildren().addAll(bReserver, bPending, bGenerer, bConflits, bHistorique);
            navSection(nav, "UNIVERSITÉ");
            nav.getChildren().addAll(bAnnonces, bExamens, bMaintenance);
            navSection(nav, "INTELLIGENCE ARTIFICIELLE"); nav.getChildren().add(bChat);
            navSection(nav, "NOTIFICATIONS"); nav.getChildren().add(bNotif);
        } else { // ADMIN
            navSection(nav, "PLANNING"); nav.getChildren().add(bEmploi);
            bSalles = nb("🏛️  Salles & Réservations");
            bRech   = nb("🔍  Recherche intelligente");
            nav.getChildren().addAll(bSalles, bRech);
            navSection(nav, "ADMINISTRATION");
            bUsers      = nb("👥  Utilisateurs");
            bStats      = nb("📊  Statistiques");
            bHistorique = nb("🕐  Historique");
            bGenerer    = nb("🔧  Générer emploi du temps");
            bConflits   = nb("⚠️  Conflits");
            bReserver   = nb("📌  Nouvelle réservation");
            nav.getChildren().addAll(bUsers, bStats, bHistorique, bGenerer, bConflits, bReserver);
            navSection(nav, "UNIVERSITÉ");
            nav.getChildren().addAll(bAnnonces, bExamens, bMaintenance);
            navSection(nav, "INTELLIGENCE ARTIFICIELLE"); nav.getChildren().add(bChat);
            navSection(nav, "NOTIFICATIONS"); nav.getChildren().add(bNotif);
        }
        ns.setContent(nav);
        sidebar.getChildren().addAll(brand, ns);

        // Footer
        boolean dbOk = DatabaseConnection.isConnected();
        Label dbStatus = new Label(dbOk ? "🟢 Base connectée" : "🟡 Mode démo");
        dbStatus.setStyle("-fx-font-size:10px; -fx-text-fill:" + (dbOk ? Theme.GREEN : Theme.YELLOW) + "; -fx-font-weight:600;");
        Label av = new Label(getInitials(user));
        av.setStyle(Theme.avatar() + " -fx-min-width:36; -fx-min-height:36; -fx-max-width:36; -fx-max-height:36;");
        String niveauSuffix = (user.isEtudiant() && user.getNiveau() != null) ? " — " + user.getNiveau() : "";
        Label userName = new Label(user.getPrenom() + " " + user.getNom());
        userName.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        Label userRole = new Label(roleBadge(user.getRole()) + niveauSuffix);
        userRole.setStyle("-fx-font-size:10px; -fx-text-fill:" + roleColor(user.getRole()) + "; -fx-font-weight:700;");
        VBox ui = new VBox(2);
        ui.getChildren().addAll(userName, userRole);
        HBox userRow = new HBox(10);
        userRow.setAlignment(Pos.CENTER_LEFT);
        userRow.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:11; -fx-padding:10 12; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:11; -fx-border-width:1;");
        userRow.getChildren().addAll(av, ui);
        Button btnOut = new Button("🚪  Déconnexion");
        btnOut.setMaxWidth(Double.MAX_VALUE);
        Theme.applyHover(btnOut, Theme.btnLogout(),
                "-fx-background-color:rgba(255,71,87,0.28); -fx-text-fill:" + Theme.RED + "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:9 16; -fx-background-radius:9; -fx-cursor:hand; -fx-max-width:infinity; -fx-alignment:CENTER_LEFT; -fx-border-color:rgba(255,71,87,0.45); -fx-border-radius:9; -fx-border-width:1;");
        btnOut.setOnAction(e -> {
            NotificationService.stopPolling();
            PresenceTracker.stopPresence();
            UserSession.getInstance().deconnecter();
            afficherLogin();
        });
        VBox footer = new VBox(10);
        footer.setPadding(new Insets(12, 12, 16, 12));
        footer.setStyle("-fx-border-color:" + Theme.BORDER + " transparent transparent transparent; -fx-border-width:1 0 0 0;");
        footer.getChildren().addAll(dbStatus, userRow, btnOut);
        sidebar.getChildren().add(footer);

        // Wiring
        Button fReserver=bReserver, fPending=bPending, fGenerer=bGenerer, fConflits=bConflits;
        Button fHistorique=bHistorique, fUsers=bUsers, fStats=bStats;
        Button fSalles=bSalles, fRech=bRech;
        Button[] allBtns = {bDash,bEmploi,fSalles,fRech,bChat,bNotif,bAnnonces,bExamens,bMaintenance,fReserver,fPending,fGenerer,fConflits,fHistorique,fUsers,fStats};

        bDash.setOnAction(e   -> { sa(allBtns,bDash);        setContent(contentScroll, buildDashboardContent(user)); });
        bEmploi.setOnAction(e -> { sa(allBtns,bEmploi);      setContent(contentScroll, new MonEmploiDuTempsPage(this).build()); });
        bChat.setOnAction(e   -> { sa(allBtns,bChat);        setContent(contentScroll, new ChatbotIAPage().build()); });
        bNotif.setOnAction(e  -> { sa(allBtns,bNotif);       setContent(contentScroll, (Pane) new NotificationsPage(user).build()); });
        bAnnonces.setOnAction(e    -> { sa(allBtns,bAnnonces);    setContent(contentScroll, new AnnoncesPage(this).build()); });
        bExamens.setOnAction(e     -> { sa(allBtns,bExamens);     setContent(contentScroll, new ExamensPage(this).build()); });
        bMaintenance.setOnAction(e -> { sa(allBtns,bMaintenance); setContent(contentScroll, new MaintenancePage(this).build()); });
        if (fSalles   != null) fSalles.setOnAction(e   -> { sa(allBtns,fSalles);   setContent(contentScroll, new SallesPage(this).build()); });
        if (fRech     != null) fRech.setOnAction(e     -> { sa(allBtns,fRech);     setContent(contentScroll, new RecherchePage(this).build()); });
        if (fPending  != null) fPending.setOnAction(e  -> { sa(allBtns,fPending);  setContent(contentScroll, new PendingPage(this).build()); });
        if (fConflits != null) fConflits.setOnAction(e -> { sa(allBtns,fConflits); setContent(contentScroll, new ConflitsPage(this).build()); });
        if (fUsers    != null) fUsers.setOnAction(e    -> { sa(allBtns,fUsers);    setContent(contentScroll, new UsersPage(this).build()); });
        if (fReserver != null) fReserver.setOnAction(e -> {
            if (user.isEtudiant()) {
                new Alert(Alert.AlertType.WARNING, "Les étudiants ne peuvent pas réserver de salles.\nContactez votre gestionnaire.").showAndWait();
                return;
            }
            sa(allBtns, fReserver);
            setContent(contentScroll, new ReservationPage(this).build(null));
        });
        if (fGenerer    != null) fGenerer.setOnAction(e    -> {
            // Choix entre l'ancien générateur et le nouveau DnD
            Alert choice = new Alert(Alert.AlertType.CONFIRMATION);
            choice.setTitle("Mode de planification");
            choice.setHeaderText(null);
            choice.setContentText("Choisissez votre mode de planification :");
            ButtonType btnAuto = new ButtonType("🤖 Génération automatique IA");
            ButtonType btnDnD  = new ButtonType("🗓️ Planificateur Drag & Drop");
            ButtonType btnAnn  = new ButtonType("Annuler", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
            choice.getButtonTypes().setAll(btnAuto, btnDnD, btnAnn);
            choice.getDialogPane().setStyle("-fx-background-color:" + Theme.SURFACE + ";");
            choice.showAndWait().ifPresent(bt -> {
                if (bt == btnAuto) new GenererEmploiDuTempsPage().show();
                else if (bt == btnDnD) new SmartSchedulerDnD().show();
            });
        });
        if (fHistorique != null) fHistorique.setOnAction(e -> new HistoriquePage().show());

        if (fStats      != null) fStats.setOnAction(e      -> new StatisticsPage().show());
        return sidebar;
    }

    // ════ DASHBOARD CONTENT ════
    private Pane buildDashboardContent(Utilisateur user) {
        VBox content = new VBox(24);
        content.setPadding(new Insets(28, 34, 40, 34));
        content.setStyle("-fx-background-color:" + Theme.BG + ";");

        Label wlbl = new Label("Bienvenue, " + user.getPrenom() + " 👋");
        wlbl.setStyle(Theme.title(22));
        Label dlbl = new Label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", Locale.FRENCH)));
        dlbl.setStyle(Theme.subtitle());
        VBox hl = new VBox(4);
        hl.getChildren().addAll(wlbl, dlbl);
        if (user.isEtudiant()) {
            HBox clsRow = new HBox(8);
            clsRow.setAlignment(Pos.CENTER_LEFT);
            clsRow.setPadding(new Insets(4, 0, 0, 0));
            if (user.getNiveau()    != null) clsRow.getChildren().add(quickBadge(Theme.niveauLabel(user.getNiveau()), Theme.niveauColor(user.getNiveau())));
            if (user.getGroupeNom() != null) clsRow.getChildren().add(quickBadge("📚 " + user.getGroupeNom(), Theme.ACCENT));
            if (!clsRow.getChildren().isEmpty()) hl.getChildren().add(clsRow);
        }
        HBox.setHgrow(hl, Priority.ALWAYS);
        Label rl = new Label(roleBadge(user.getRole()));
        rl.setStyle("-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + roleColor(user.getRole()) + "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:7 16; -fx-background-radius:20; -fx-border-color:rgba(61,126,255,0.28); -fx-border-radius:20; -fx-border-width:1;");
        HBox hdr = new HBox();
        hdr.setAlignment(Pos.CENTER_LEFT);
        hdr.getChildren().addAll(hl, rl);

        HBox kpis = buildKPIs(user);
        HBox iaBanner = buildIABanner(user);

        VBox leftCol = new VBox(18);
        HBox.setHgrow(leftCol, Priority.ALWAYS);
        // Widget chart animé temps réel
        VBox occChart = new OccupancyChartWidget().build();
        leftCol.getChildren().addAll(occChart, buildCard("📖 Cours du jour", buildCoursDuJour(user)));
        VBox rightCol = new VBox(18);
        rightCol.setMinWidth(308); rightCol.setMaxWidth(308);
        rightCol.getChildren().addAll(buildCard("⚡ Actions rapides", buildActions(user)), buildCard("🕐 Activité récente", buildActivity()));
        // Live Dashboard widget
        VBox liveWidget = new LiveDashboardWidget().build();

        // Conflict Predictor IA
        VBox predWidget = ConflictPredictor.buildWidget();
        rightCol.getChildren().add(predWidget);

        HBox mainGrid = new HBox(18);
        mainGrid.getChildren().addAll(leftCol, rightCol);
        content.getChildren().addAll(hdr, kpis, iaBanner, liveWidget, mainGrid);
        return content;
    }

    private HBox buildKPIs(Utilisateur user) {
        HBox kpis = new HBox(14);
        // ── KPIs depuis la vraie base de données ──
        int sallesDispo = 0, coursAujourdhui = 0, conflitsActifs = 0, enAttente = 0;
        int mesCours = 0, mesGroupes = 0;
        try (java.sql.Connection conn = com.univ.univscheduler.db.DatabaseConnection.getConnection()) {
            // Salles disponibles maintenant
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM salles WHERE statut='Disponible'");
                 java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next()) sallesDispo = rs.getInt(1);
            }
            // Cours aujourd'hui (réservations VALIDEE + cours planifiés)
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM reservations_ponctuelles WHERE statut='VALIDEE' AND date_reservation=CURDATE()");
                 java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next()) coursAujourdhui = rs.getInt(1);
            }
            // Conflits actifs
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM conflits WHERE statut='ACTIF'");
                 java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next()) conflitsActifs = rs.getInt(1);
            }
            // En attente de validation
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM reservations_ponctuelles WHERE statut='EN_ATTENTE'");
                 java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next()) enAttente = rs.getInt(1);
            }
            // Pour enseignant : ses cours
            if (user.isEnseignant()) {
                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(*) FROM cours WHERE enseignant_id=? AND actif=1")) {
                    ps.setInt(1, user.getId());
                    try (java.sql.ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) mesCours = rs.getInt(1);
                    }
                }
                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(DISTINCT groupe_id) FROM cours WHERE enseignant_id=? AND actif=1")) {
                    ps.setInt(1, user.getId());
                    try (java.sql.ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) mesGroupes = rs.getInt(1);
                    }
                }
            }
        } catch (java.sql.SQLException ignored) {
            // mode démo : valeurs par défaut conservées
            sallesDispo = 14; coursAujourdhui = 8; conflitsActifs = 3; enAttente = 5; mesCours = 18; mesGroupes = 4;
        }

        if (user.isEtudiant()) {
            kpis.getChildren().addAll(
                kpiCard("📅","COURS CETTE SEMAINE", String.valueOf(coursAujourdhui), "aujourd'hui planifiés", Theme.ACCENT,  "rgba(61,126,255,0.15)"),
                kpiCard("🏛️","SALLES DISPONIBLES",  String.valueOf(sallesDispo),    "sur le campus",         Theme.ACCENT2, "rgba(0,229,195,0.15)"),
                kpiCard("📊","MON NIVEAU", user.getNiveau()!=null?user.getNiveau():"—", "Niveau d'études",   Theme.ACCENT4, "rgba(192,132,252,0.15)"),
                kpiCard("📚","MA CLASSE",  user.getGroupeNom()!=null?user.getGroupeNom():"—", "Groupe actuel",Theme.GREEN, "rgba(0,200,150,0.15)")
            );
        } else if (user.isEnseignant()) {
            kpis.getChildren().addAll(
                kpiCard("📅","MES COURS",          String.valueOf(mesCours),       "cours planifiés",    Theme.ACCENT,  "rgba(61,126,255,0.15)"),
                kpiCard("👥","MES GROUPES",         String.valueOf(mesGroupes),     "groupes encadrés",   Theme.ACCENT2, "rgba(0,229,195,0.15)"),
                kpiCard("🏛️","SALLES DISPONIBLES", String.valueOf(sallesDispo),    "disponibles",        Theme.GREEN,   "rgba(0,200,150,0.15)"),
                kpiCard("⏳","EN ATTENTE",           String.valueOf(enAttente),      "réservations",       Theme.YELLOW,  "rgba(255,211,42,0.15)")
            );
        } else {
            kpis.getChildren().addAll(
                kpiCard("🏛️","SALLES DISPONIBLES",  String.valueOf(sallesDispo),    "/ 24 au total",      Theme.ACCENT,  "rgba(61,126,255,0.15)"),
                kpiCard("📚","COURS AUJOURD'HUI",   String.valueOf(coursAujourdhui),"réservations actives",Theme.GREEN,  "rgba(0,200,150,0.15)"),
                kpiCard("⚠️","CONFLITS ACTIFS",     String.valueOf(conflitsActifs), "à résoudre",         Theme.ACCENT3, "rgba(255,107,53,0.15)"),
                kpiCard("⏳","EN ATTENTE",           String.valueOf(enAttente),      "réservations",       Theme.YELLOW,  "rgba(255,211,42,0.15)")
            );
        }
        kpis.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        return kpis;
    }

    private HBox buildIABanner(Utilisateur user) {
        HBox banner = new HBox(14);
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.setPadding(new Insets(16, 20, 16, 20));
        banner.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:14; -fx-border-color:rgba(61,126,255,0.25); -fx-border-radius:14; -fx-border-width:1;");
        Label icon = new Label("🤖");
        icon.setStyle("-fx-font-size:26px;");
        IASchedulerEngine.OccupationAnalysis anal = IASchedulerEngine.analyserOccupation();
        Label ttl = new Label("UNIV-AI — Analyse en temps réel");
        ttl.setStyle("-fx-font-size:13px; -fx-font-weight:800; -fx-text-fill:" + Theme.ACCENT4 + ";");
        String msgText = user.isEtudiant()
                ? "Votre emploi du temps est à jour. Niveau : " + Theme.niveauLabel(user.getNiveau()) + " | Classe : " + (user.getGroupeNom() != null ? user.getGroupeNom() : "—")
                : anal.recommandationIA + "  |  Salle la + utilisée : " + anal.salleLaPlusUtilisee;
        Label msg = new Label(msgText);
        msg.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT2 + ";");
        msg.setWrapText(true);
        VBox txt = new VBox(3);
        HBox.setHgrow(txt, Priority.ALWAYS);
        txt.getChildren().addAll(ttl, msg);
        Button btnIA = new Button("💬 UNIV-AI");
        btnIA.setStyle("-fx-background-color:rgba(192,132,252,0.18); -fx-text-fill:" + Theme.ACCENT4 + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:7 16; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:rgba(192,132,252,0.35); -fx-border-radius:20; -fx-border-width:1;");
        banner.getChildren().addAll(icon, txt, btnIA);
        return banner;
    }

    private VBox kpiCard(String icon, String label, String val, String sub, String col, String bg) {
        VBox c = new VBox(10);
        c.setPadding(new Insets(20, 22, 20, 22));
        c.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:14; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:14; -fx-border-width:1;");
        Label lbl = new Label(label);
        lbl.setStyle(Theme.kpiLabel());
        HBox.setHgrow(lbl, Priority.ALWAYS);
        Label icn = new Label(icon);
        icn.setStyle("-fx-font-size:20px; -fx-opacity:0.45;");
        HBox top = new HBox();
        top.setAlignment(Pos.CENTER_LEFT);
        top.getChildren().addAll(lbl, icn);
        int fs = val.length() > 3 ? 18 : 32;
        Label v = new Label(val);
        v.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:" + fs + "px; -fx-font-weight:900; -fx-text-fill:" + col + ";");
        Label subLbl = new Label(sub);
        subLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        c.getChildren().addAll(top, v, subLbl);
        c.setOnMouseEntered(e -> c.setStyle("-fx-background-color:" + bg + "; -fx-background-radius:14; -fx-border-color:rgba(61,126,255,0.3); -fx-border-radius:14; -fx-border-width:1; -fx-effect:dropshadow(gaussian,rgba(0,0,0,0.3),14,0,0,4);"));
        c.setOnMouseExited(e  -> c.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-background-radius:14; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:14; -fx-border-width:1;"));
        return c;
    }

    private VBox buildCard(String title, javafx.scene.Node content) {
        VBox card = new VBox(0);
        card.setStyle(Theme.card());
        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        HBox ch = new HBox();
        ch.setStyle(Theme.cardHeader());
        ch.setAlignment(Pos.CENTER_LEFT);
        ch.getChildren().add(titleLbl);
        VBox body = new VBox(0);
        body.setPadding(new Insets(14));
        body.getChildren().add(content);
        card.getChildren().addAll(ch, body);
        return card;
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private TableView<SalleRow> buildOccTable() {
        TableView<SalleRow> t = new TableView<>();
        t.setStyle(Theme.table() + " -fx-pref-height:210; -fx-fixed-cell-size:34;");
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        TableColumn<SalleRow,String> c1 = col2("Salle","numero",90);
        TableColumn<SalleRow,String> c2 = col2("Type","type",140);
        TableColumn<SalleRow,String> c3 = col2("Cap.","capacite",70);
        TableColumn<SalleRow,String> c4 = col2("Statut","statut",100);
        c4.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                setStyle("Disponible".equals(v) ? "-fx-text-fill:" + Theme.GREEN + "; -fx-font-weight:800;" : "-fx-text-fill:" + Theme.RED + "; -fx-font-weight:800;");
            }
        });
        t.getColumns().addAll(c1, c2, c3, c4);
        try (Connection conn = DatabaseConnection.getConnection();
             ResultSet rs = conn.createStatement().executeQuery(
                 "SELECT numero, type_salle, capacite, statut FROM salles ORDER BY numero LIMIT 10")) {
            ObservableList<SalleRow> db = FXCollections.observableArrayList();
            while (rs.next()) {
                String statut = rs.getString("statut");
                db.add(new SalleRow(rs.getString("numero"), rs.getString("type_salle"),
                        String.valueOf(rs.getInt("capacite")), statut != null ? statut : "—"));
            }
            t.setItems(db);
        } catch (Exception e) {
            // BD inaccessible : table vide avec message
            ObservableList<SalleRow> empty = FXCollections.observableArrayList();
            t.setItems(empty);
            t.setPlaceholder(new Label("Base de données non disponible"));
        }
        return t;
    }

    /**
     * [BUGFIX-V6] Cours du jour filtrés par rôle et groupe de l'utilisateur.
     * - Étudiant  → uniquement son groupe (groupe_id) + publie=1
     * - Enseignant → uniquement ses cours (enseignant_id) + publie=1
     * - Gestionnaire/Admin → tous les cours publiés du jour
     */
    private VBox buildCoursDuJour(Utilisateur user) {
        VBox box = new VBox(8);
        java.util.List<String[]> coursList = new java.util.ArrayList<>();

        // Construction dynamique de la requête selon le rôle
        StringBuilder sqlSb = new StringBuilder(
            "SELECT TIME_FORMAT(cr.heure_debut,'%H:%i') AS heure, m.nom AS matiere, " +
            "CONCAT(u.prenom,' ',u.nom) AS prof, s.numero AS salle, " +
            "c.type_cours, g.nom AS groupe " +
            "FROM cours c " +
            "JOIN matieres m ON c.matiere_id=m.id " +
            "JOIN utilisateurs u ON c.enseignant_id=u.id " +
            "JOIN groupes g ON c.groupe_id=g.id " +
            "LEFT JOIN salles s ON c.salle_id=s.id " +
            "JOIN creneaux cr ON c.creneau_id=cr.id " +
            "WHERE c.actif=1 AND c.publie=1 " +
            "AND cr.jour_semaine=CASE DAYOFWEEK(CURDATE()) " +
            "WHEN 2 THEN 'LUNDI' WHEN 3 THEN 'MARDI' WHEN 4 THEN 'MERCREDI' " +
            "WHEN 5 THEN 'JEUDI' WHEN 6 THEN 'VENDREDI' WHEN 7 THEN 'SAMEDI' " +
            "ELSE 'LUNDI' END "
        );

        // Filtre selon rôle
        if (user.isEtudiant() && user.getGroupeId() > 0) {
            sqlSb.append("AND c.groupe_id = ? ");
        } else if (user.isEnseignant()) {
            sqlSb.append("AND c.enseignant_id = ? ");
        }
        sqlSb.append("ORDER BY cr.heure_debut LIMIT 6");

        try (java.sql.Connection conn = com.univ.univscheduler.db.DatabaseConnection.getConnection();
             java.sql.PreparedStatement ps = conn.prepareStatement(sqlSb.toString())) {
            if (user.isEtudiant() && user.getGroupeId() > 0) {
                ps.setInt(1, user.getGroupeId());
            } else if (user.isEnseignant()) {
                ps.setInt(1, user.getId());
            }
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    coursList.add(new String[]{
                        rs.getString("heure"),
                        rs.getString("matiere"),
                        rs.getString("prof"),
                        rs.getString("salle") != null ? rs.getString("salle") : "—",
                        rs.getString("type_cours"),
                        rs.getString("groupe")
                    });
                }
            }
        } catch (java.sql.SQLException ignored) {}

        if (coursList.isEmpty()) {
            Label vide = new Label("Aucun cours planifié pour aujourd'hui.");
            vide.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + ";");
            box.getChildren().add(vide);
            return box;
        }

        String[][] cours = coursList.toArray(new String[0][]);
        for (String[] c : cours) {
            String tc = "CM".equals(c[4]) ? Theme.ACCENT : "TD".equals(c[4]) ? Theme.ACCENT2 : Theme.ACCENT3;
            String bg = "CM".equals(c[4]) ? "rgba(61,126,255,0.1)" : "TD".equals(c[4]) ? "rgba(0,229,195,0.1)" : "rgba(255,107,53,0.1)";
            Label h = new Label(c[0]);
            h.setStyle("-fx-font-size:12px; -fx-font-weight:900; -fx-text-fill:" + tc + "; -fx-min-width:46;");
            Label matLbl = new Label(c[1]);
            matLbl.setStyle("-fx-font-size:12px; -fx-font-weight:800; -fx-text-fill:" + Theme.TEXT + ";");
            Label infoLbl = new Label(c[2] + " • " + c[3]);
            infoLbl.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
            Label nivBadge = new Label(c[5]);
            nivBadge.setStyle("-fx-font-size:9px; -fx-font-weight:700; -fx-text-fill:" + Theme.ACCENT4 + "; -fx-padding:1 6; -fx-background-color:rgba(192,132,252,0.12); -fx-background-radius:8;");
            HBox infoRow = new HBox(6, infoLbl, nivBadge);
            VBox info = new VBox(2);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.getChildren().addAll(matLbl, infoRow);
            Label tl = new Label(c[4]);
            tl.setStyle("-fx-font-size:10px; -fx-font-weight:800; -fx-padding:3 9; -fx-background-color:" + bg + "; -fx-text-fill:" + tc + "; -fx-background-radius:12; -fx-border-color:" + tc + "; -fx-border-radius:12; -fx-border-width:1;");
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT); row.setPadding(new Insets(8, 12, 8, 12));
            row.setStyle("-fx-background-color:" + bg + "; -fx-background-radius:10;");
            row.getChildren().addAll(h, info, tl);
            box.getChildren().add(row);
        }
        return box;
    }

    private VBox buildActions(Utilisateur user) {
        VBox box = new VBox(8);
        String[][] acts;
        if (user.isAdmin())
            acts = new String[][]{ {"👥  Utilisateurs",Theme.ACCENT},{"📊  Statistiques",Theme.ACCENT4},{"🔧  Emploi du temps",Theme.GREEN} };
        else if (user.isGestionnaire())
            acts = new String[][]{ {"📌  Nouvelle réservation",Theme.ACCENT},{"⏳  Valider demandes",Theme.GREEN},{"🔧  Générer emploi",Theme.ACCENT2},{"⚠️  Conflits",Theme.ACCENT3} };
        else if (user.isEnseignant())
            acts = new String[][]{ {"📅  Mon emploi du temps",Theme.ACCENT},{"📌  Réserver une salle",Theme.ACCENT2},{"🔍  Chercher salle",Theme.ACCENT4} };
        else
            acts = new String[][]{ {"📅  Mon emploi du temps",Theme.ACCENT},{"🔍  Chercher une salle",Theme.ACCENT2},{"🤖  Demander à UNIV-AI",Theme.ACCENT4} };
        for (String[] a : acts) {
            Button b = new Button(a[0]);
            String color = a[1];
            String sn = "-fx-background-color:rgba(61,126,255,0.07); -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-size:12px; -fx-font-weight:600; -fx-padding:11 14; -fx-background-radius:10; -fx-cursor:hand; -fx-alignment:CENTER_LEFT; -fx-max-width:infinity; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:10; -fx-border-width:1;";
            String sh = "-fx-background-color:rgba(61,126,255,0.16); -fx-text-fill:" + color + "; -fx-font-size:12px; -fx-font-weight:800; -fx-padding:11 14; -fx-background-radius:10; -fx-cursor:hand; -fx-alignment:CENTER_LEFT; -fx-max-width:infinity; -fx-border-color:rgba(61,126,255,0.4); -fx-border-radius:10; -fx-border-width:1;";
            b.setStyle(sn); b.setMaxWidth(Double.MAX_VALUE);
            b.setOnMouseEntered(e -> b.setStyle(sh)); b.setOnMouseExited(e -> b.setStyle(sn));
            box.getChildren().add(b);
        }
        return box;
    }

    private VBox buildActivity() {
        VBox box = new VBox(10);
        // [BUGFIX] Activité récente depuis logs_activite (et non données fictives)
        java.util.List<String[]> actList = new java.util.ArrayList<>();
        try (java.sql.Connection conn = com.univ.univscheduler.db.DatabaseConnection.getConnection();
             java.sql.PreparedStatement ps = conn.prepareStatement(
                "SELECT l.action, l.description, l.created_at, " +
                "CONCAT(u.prenom,' ',u.nom) AS utilisateur " +
                "FROM logs_activite l " +
                "LEFT JOIN utilisateurs u ON l.utilisateur_id=u.id " +
                "ORDER BY l.created_at DESC LIMIT 5");
             java.sql.ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String action = rs.getString("action");
                String desc = rs.getString("description");
                String ts = rs.getTimestamp("created_at").toLocalDateTime()
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"));
                String color;
                if (action.contains("CONNEXION")) color = Theme.ACCENT;
                else if (action.contains("RESOUDRE") || action.contains("VALIDER")) color = Theme.GREEN;
                else if (action.contains("CONFLIT") || action.contains("ABSENCE")) color = Theme.ACCENT3;
                else if (action.contains("GENERER") || action.contains("EXPORT")) color = Theme.ACCENT2;
                else color = Theme.ACCENT4;
                actList.add(new String[]{color, action.replace("_", " "), desc != null ? desc : "—", ts});
            }
        } catch (java.sql.SQLException ignored) {}
        String[][] acts = actList.isEmpty() ? new String[][]{
            {Theme.TEXT3, "Aucune activité", "Aucun log disponible", "—"}
        } : actList.toArray(new String[0][]);
        for (String[] a : acts) {
            Label dot = new Label("●");
            dot.setStyle("-fx-font-size:8px; -fx-text-fill:" + a[0] + "; -fx-padding:3 0 0 0;");
            Label actLbl = new Label(a[1]);
            actLbl.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
            Label desc = new Label(a[2]);
            desc.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
            HBox.setHgrow(desc, Priority.ALWAYS);
            Label time = new Label(a[3]);
            time.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
            HBox det = new HBox(6);
            det.getChildren().addAll(desc, time);
            VBox info = new VBox(2);
            info.getChildren().addAll(actLbl, det);
            HBox row = new HBox(10);
            row.setAlignment(Pos.TOP_LEFT);
            row.getChildren().addAll(dot, info);
            box.getChildren().add(row);
        }
        return box;
    }

    // ════ AUTH ════
    Utilisateur verifierConnexion(String email, String mdp) {
        // [BUGFIX] Authentification uniquement depuis la base de données
        // Aucun compte demo hardcodé (synchronisation BD obligatoire)
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     // [BUGFIX-V7] Si pas dans etudiants_groupe, cherche le groupe via utilisateurs.niveau
                     "SELECT u.id,u.nom,u.prenom,u.email,u.role," +
                     "COALESCE(eg.groupe_id, g2.id) AS groupe_id," +
                     "COALESCE(g.nom, g2.nom) AS groupe_nom," +
                     "COALESCE(g.niveau, u.niveau, g2.niveau) AS niveau," +
                     "d.nom AS departement " +
                     "FROM utilisateurs u " +
                     "LEFT JOIN etudiants_groupe eg ON u.id=eg.etudiant_id " +
                     "LEFT JOIN groupes g ON eg.groupe_id=g.id " +
                     "LEFT JOIN groupes g2 ON g2.niveau=u.niveau AND eg.groupe_id IS NULL " +
                     "LEFT JOIN departements d ON COALESCE(g.departement_id, g2.departement_id)=d.id " +
                     "WHERE u.email=? AND u.mot_de_passe=? AND u.actif=1 LIMIT 1")) {
            ps.setString(1, email); ps.setString(2, mdp);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                Utilisateur u = new Utilisateur();
                u.setId(rs.getInt("id")); u.setNom(rs.getString("nom"));
                u.setPrenom(rs.getString("prenom")); u.setEmail(rs.getString("email")); u.setRole(rs.getString("role"));
                if ("ETUDIANT".equals(u.getRole())) {
                    u.setGroupeId(rs.getInt("groupe_id")); u.setGroupeNom(rs.getString("groupe_nom"));
                    u.setNiveau(rs.getString("niveau")); u.setDepartement(rs.getString("departement"));
                }
                return u;
            }
        } catch (Exception ignored) {}
        return null;
    }

    void logConnexion(int userId) {
        new Thread(() -> {
            try (Connection c = DatabaseConnection.getConnection();
                 PreparedStatement ps = c.prepareStatement("INSERT INTO logs_activite(utilisateur_id,action,description) VALUES(?,?,?)")) {
                ps.setInt(1,userId); ps.setString(2,"CONNEXION"); ps.setString(3,"Connexion réussie");
                ps.executeUpdate();
            } catch (Exception ignored) {}
        }).start();
    }

    // ════ UTILITAIRES ════
    void setContent(ScrollPane scroll, Pane content) {
        content.setOpacity(0); scroll.setContent(content);
        FadeTransition ft = new FadeTransition(Duration.millis(220), content);
        ft.setToValue(1); ft.play();
    }
    private void sa(Button[] all, Button active) {
        for (Button b : all) {
            if (b == null) continue;
            b.setStyle(b == active ? Theme.navItemActive() : Theme.navItem());
        }
    }
    Button nb(String text) {
        Button b = new Button(text); b.setMaxWidth(Double.MAX_VALUE); b.setStyle(Theme.navItem());
        b.setOnMouseEntered(e -> { if (!b.getStyle().contains(Theme.ACCENT)) b.setStyle(Theme.navItemHover()); });
        b.setOnMouseExited(e  -> { if (!b.getStyle().contains(Theme.ACCENT)) b.setStyle(Theme.navItem()); });
        return b;
    }
    private void navSection(VBox nav, String label) {
        Label l = new Label(label); l.setStyle(Theme.sidebarLabel());
        if (!nav.getChildren().isEmpty()) l.setPadding(new Insets(10, 0, 4, 8));
        nav.getChildren().add(l);
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private <T> TableColumn<T,String> col2(String t, String p, int w) {
        TableColumn<T,String> c = new TableColumn<>(t);
        c.setCellValueFactory(new PropertyValueFactory<>(p)); c.setPrefWidth(w); return c;
    }
    private String getInitials(Utilisateur user) {
        String p = (user.getPrenom()!=null && !user.getPrenom().isBlank()) ? user.getPrenom().substring(0,1) : "?";
        String n = (user.getNom()   !=null && !user.getNom().isBlank())    ? user.getNom().substring(0,1)    : "";
        return (p + n).toUpperCase();
    }
    private String safeGroupeNom(Utilisateur u) { return u.getGroupeNom()!=null ? u.getGroupeNom() : "—"; }
    private Label quickBadge(String text, String color) {
        Label l = new Label(text);
        l.setStyle("-fx-background-color:rgba(61,126,255,0.1); -fx-text-fill:" + color + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 10; -fx-background-radius:12;");
        return l;
    }
    private String roleBadge(String r) {
        return switch (r) { case "ADMIN"->"🛡️ Administrateur"; case "GESTIONNAIRE"->"⚙️ Gestionnaire"; case "ENSEIGNANT"->"👨‍🏫 Enseignant"; case "ETUDIANT"->"🎓 Étudiant"; default->r; };
    }
    private String roleColor(String r) {
        return switch (r) { case "ADMIN"->Theme.ACCENT4; case "GESTIONNAIRE"->Theme.ACCENT; case "ENSEIGNANT"->Theme.GREEN; case "ETUDIANT"->Theme.ACCENT2; default->Theme.TEXT2; };
    }
    private Circle makeGlow(double x, double y, double r, String color) {
        Circle c = new Circle(x, y, r); c.setFill(Color.web(color, 0.045)); c.setStroke(Color.web(color, 0.09)); return c;
    }
    private void animateFloat(Circle c, double fy, double ty) {
        TranslateTransition t = new TranslateTransition(Duration.seconds(4+Math.random()*2), c);
        t.setFromY(fy); t.setToY(ty); t.setAutoReverse(true); t.setCycleCount(Timeline.INDEFINITE); t.play();
    }
    private void shake(VBox node) {
        TranslateTransition t = new TranslateTransition(Duration.millis(60), node);
        t.setFromX(-9); t.setToX(9); t.setCycleCount(4); t.setAutoReverse(true);
        t.setOnFinished(e -> node.setTranslateX(0)); t.play();
    }
    public static void main(String[] args) { launch(args); }

    public static class SalleRow {
        private final SimpleStringProperty numero, type, capacite, statut;
        public SalleRow(String n, String t, String c, String s) {
            numero=new SimpleStringProperty(n); type=new SimpleStringProperty(t);
            capacite=new SimpleStringProperty(c); statut=new SimpleStringProperty(s);
        }
        public String getNumero()   { return numero.get();   }
        public String getType()     { return type.get();     }
        public String getCapacite() { return capacite.get(); }
        public String getStatut()   { return statut.get();   }
    }
}

