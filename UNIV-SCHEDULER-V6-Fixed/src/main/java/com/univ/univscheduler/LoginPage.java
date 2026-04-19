package com.univ.univscheduler;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * LoginPage — Connexion premium UNIV-SCHEDULER
 * Split-panel : gauche bleu animé / droite formulaire blanc
 * Thème : #3D7EFF fond clair, texte sombre
 */
public class LoginPage {

    private final HelloApplication app;
    private final Stage stage;

    public LoginPage(HelloApplication app, Stage stage) {
        this.app   = app;
        this.stage = stage;
    }

    public void show() {
        HBox root = new HBox();
        root.setStyle("-fx-background-color:#F0F4FF;");

        StackPane leftPane = buildLeftPanel();
        leftPane.setPrefWidth(460);
        leftPane.setMinWidth(360);

        Region divider = new Region();
        divider.setMinWidth(1);
        divider.setMaxWidth(1);
        divider.setStyle("-fx-background-color:#C2D4F8;");

        VBox rightPane = buildRightPanel();
        HBox.setHgrow(rightPane, Priority.ALWAYS);

        root.getChildren().addAll(leftPane, divider, rightPane);

        root.setOpacity(0);
        root.setTranslateY(16);
        FadeTransition ft = new FadeTransition(Duration.millis(500), root); ft.setToValue(1);
        TranslateTransition tt = new TranslateTransition(Duration.millis(500), root);
        tt.setToY(0); tt.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(ft, tt).play();

        Scene scene = new Scene(root, 1100, 680);
        stage.setScene(scene);
        stage.setMinWidth(880);
        stage.setMinHeight(580);
        stage.show();
    }

    // ════ PANNEAU GAUCHE ════
    private StackPane buildLeftPanel() {
        Pane bg = new Pane();
        bg.setStyle("-fx-background-color:#3D7EFF;");

        // Cercles décoratifs (variations de bleu sur fond bleu)
        Circle g1 = glow(80,  120, 160, "#FFFFFF", 0.06);
        Circle g2 = glow(380, 480, 200, "#1A55CC", 0.25);
        Circle g3 = glow(30,  560, 90,  "#FFFFFF", 0.05);
        animateFloat(g1, -18, 18, 5.5);
        animateFloat(g2,  12,-12, 4.0);
        animateFloat(g3, -10, 20, 6.5);
        bg.getChildren().addAll(g1, g2, g3);

        // Grille légère
        for (int i = 0; i < 12; i++) {
            Region vl = new Region();
            vl.setLayoutX(i * 42); vl.setLayoutY(0);
            vl.setPrefWidth(0.5);  vl.setPrefHeight(720);
            vl.setStyle("-fx-background-color:rgba(255,255,255,0.06);");
            bg.getChildren().add(vl);
        }
        for (int i = 0; i < 18; i++) {
            Region hl = new Region();
            hl.setLayoutX(0); hl.setLayoutY(i * 42);
            hl.setPrefWidth(520); hl.setPrefHeight(0.5);
            hl.setStyle("-fx-background-color:rgba(255,255,255,0.06);");
            bg.getChildren().add(hl);
        }

        VBox content = new VBox(0);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(60, 50, 60, 50));

        // Emblème
        StackPane emblem = buildEmblem();
        Region sp1 = new Region(); sp1.setMinHeight(30);

        Label title = new Label("UNIV-SCHEDULER");
        title.setStyle("-fx-font-family:'Arial Black'; -fx-font-size:28px; -fx-font-weight:900; -fx-text-fill:white; -fx-letter-spacing:1px;");

        Label univ = new Label("Université Iba Der Thiam de Thiès");
        univ.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:rgba(255,255,255,0.65);");

        Region sp2 = new Region(); sp2.setMinHeight(6);
        Label tag  = new Label("Gestion intelligente des salles et emplois du temps");
        tag.setStyle("-fx-font-size:11px; -fx-text-fill:rgba(255,255,255,0.50); -fx-wrap-text:true;");
        tag.setMaxWidth(300); tag.setAlignment(Pos.CENTER);

        Region sp3 = new Region(); sp3.setMinHeight(28);
        HBox sep = buildOrnamentalSep();
        Region sp4 = new Region(); sp4.setMinHeight(24);

        Label quote  = new Label("« La lecture ouvre des portes");
        Label quote2 = new Label("que rien ne peut fermer »");
        quote.setStyle("-fx-font-size:13px;  -fx-text-fill:rgba(255,255,255,0.55); -fx-font-style:italic;");
        quote2.setStyle("-fx-font-size:13px; -fx-text-fill:rgba(255,255,255,0.55); -fx-font-style:italic;");

        Region sp5 = new Region(); sp5.setMinHeight(36);
        HBox stats = buildStatsRow();
        Region sp6 = new Region(); sp6.setMinHeight(36);

        Label aiTag = new Label("✨  Propulsé par UNIV-AI");
        aiTag.setStyle("-fx-background-color:rgba(255,255,255,0.15); -fx-text-fill:white;" +
                       " -fx-font-size:11px; -fx-font-weight:700; -fx-padding:6 18;" +
                       " -fx-background-radius:20; -fx-border-color:rgba(255,255,255,0.3);" +
                       " -fx-border-radius:20; -fx-border-width:1;");

        content.getChildren().addAll(emblem, sp1, title, univ, sp2, tag, sp3, sep, sp4,
                                     quote, quote2, sp5, stats, sp6, aiTag);

        StackPane pane = new StackPane(bg, content);
        return pane;
    }

    private StackPane buildEmblem() {
        Circle outer = new Circle(52);
        outer.setFill(Color.TRANSPARENT);
        outer.setStroke(Color.web("#FFFFFF", 0.40));
        outer.setStrokeWidth(1.2);

        Circle mid = new Circle(38);
        mid.setFill(Color.web("#FFFFFF", 0.10));
        mid.setStroke(Color.web("#FFFFFF", 0.25));
        mid.setStrokeWidth(0.8);

        Label ico = new Label("🎓");
        ico.setStyle("-fx-font-size:30px;");

        RotateTransition rt = new RotateTransition(Duration.seconds(22), outer);
        rt.setByAngle(360); rt.setCycleCount(Timeline.INDEFINITE);
        rt.setInterpolator(Interpolator.LINEAR); rt.play();

        return new StackPane(outer, mid, ico);
    }

    private HBox buildOrnamentalSep() {
        Region lineL = new Region(); lineL.setPrefWidth(80); lineL.setPrefHeight(0.5);
        lineL.setStyle("-fx-background-color:rgba(255,255,255,0.35);");
        Rectangle diamond = new Rectangle(6, 6);
        diamond.setFill(Color.web("#FFFFFF", 0.70)); diamond.setRotate(45);
        StackPane dWrap = new StackPane(diamond); dWrap.setPrefSize(14, 14);
        Region lineR = new Region(); lineR.setPrefWidth(80); lineR.setPrefHeight(0.5);
        lineR.setStyle("-fx-background-color:rgba(255,255,255,0.35);");
        HBox sep = new HBox(10, lineL, dWrap, lineR);
        sep.setAlignment(Pos.CENTER);
        return sep;
    }

    private HBox buildStatsRow() {
        HBox row = new HBox(44);
        row.setAlignment(Pos.CENTER);
        row.getChildren().addAll(statItem("12k+", "Livres"), statItem("24", "Salles"), statItem("100%", "Sécurisé"));
        return row;
    }

    private VBox statItem(String val, String lbl) {
        Label v = new Label(val);
        v.setStyle("-fx-font-size:22px; -fx-font-weight:900; -fx-font-family:'Arial Black'; -fx-text-fill:white;");
        Label l = new Label(lbl);
        l.setStyle("-fx-font-size:10px; -fx-text-fill:rgba(255,255,255,0.60); -fx-font-weight:700;");
        VBox b = new VBox(3, v, l); b.setAlignment(Pos.CENTER);
        return b;
    }

    // ════ PANNEAU DROIT ════
    private VBox buildRightPanel() {
        VBox pane = new VBox();
        pane.setAlignment(Pos.CENTER);
        pane.setStyle("-fx-background-color:#FFFFFF;");
        pane.setPadding(new Insets(60, 72, 60, 72));

        Label connLabel = new Label("Connexion");
        connLabel.setStyle("-fx-font-size:34px; -fx-font-family:'Arial Black'; -fx-font-weight:900; -fx-text-fill:#0D1E3D;");
        Label subLabel = new Label("Accédez à votre compte");
        subLabel.setStyle("-fx-font-size:13px; -fx-text-fill:#6B8CC4; -fx-padding:0 0 28 0;");

        Label demoLbl = new Label("CONNEXION RAPIDE");
        demoLbl.setStyle("-fx-font-size:9px; -fx-font-weight:800; -fx-text-fill:#6B8CC4; -fx-letter-spacing:1px;");

        TextField champEmail = new TextField();
        champEmail.setPromptText("Adresse email"); champEmail.setMaxWidth(Double.MAX_VALUE);
        styleField(champEmail);

        PasswordField champMdp = new PasswordField();
        champMdp.setPromptText("Mot de passe"); champMdp.setMaxWidth(Double.MAX_VALUE);
        styleField(champMdp);

        HBox demoBtns = new HBox(8); demoBtns.setAlignment(Pos.CENTER_LEFT);
        String[][] comptes = {
            {"admin@uidt.sn","admin123","🛡️ Admin"},
            {"gestionnaire@uidt.sn","gest123","⚙️ Gest."},
            {"prof@uidt.sn","prof123","👨‍🏫 Prof"},
            {"awa.diop@etud.uidt.sn","123","🎓 Étudiant"},
        };
        for (String[] c : comptes) {
            Button b = new Button(c[2]);
            String sn = "-fx-background-color:#EBF1FF; -fx-text-fill:#2A4A80; -fx-font-size:11px; -fx-font-weight:600;" +
                        " -fx-padding:6 12; -fx-background-radius:8; -fx-border-color:#C2D4F8; -fx-border-radius:8; -fx-border-width:1; -fx-cursor:hand;";
            String sh = "-fx-background-color:#D6E4FF; -fx-text-fill:#3D7EFF; -fx-font-size:11px; -fx-font-weight:700;" +
                        " -fx-padding:6 12; -fx-background-radius:8; -fx-border-color:rgba(61,126,255,0.5); -fx-border-radius:8; -fx-border-width:1.5; -fx-cursor:hand;";
            b.setStyle(sn);
            b.setOnMouseEntered(e -> b.setStyle(sh));
            b.setOnMouseExited(e  -> b.setStyle(sn));
            final String em = c[0], pw = c[1];
            b.setOnAction(e -> { champEmail.setText(em); champMdp.setText(pw); });
            demoBtns.getChildren().add(b);
        }

        Label lblE = fieldLabel("EMAIL");
        Label lblP = fieldLabel("MOT DE PASSE");

        CheckBox remember = new CheckBox("Se souvenir de moi");
        remember.setStyle("-fx-font-size:12px; -fx-text-fill:#6B8CC4; -fx-cursor:hand;");
        Label forgotLink = new Label("Mot de passe oublié ?");
        forgotLink.setStyle("-fx-font-size:12px; -fx-text-fill:#3D7EFF; -fx-cursor:hand; -fx-font-weight:700;");
        Region optSpacer = new Region(); HBox.setHgrow(optSpacer, Priority.ALWAYS);
        HBox optRow = new HBox(remember, optSpacer, forgotLink);
        optRow.setAlignment(Pos.CENTER_LEFT); optRow.setPadding(new Insets(2, 0, 18, 0));

        Button btnLogin = new Button("Se connecter  →");
        btnLogin.setMaxWidth(Double.MAX_VALUE);
        String btnSn = "-fx-background-color:#3D7EFF; -fx-text-fill:white; -fx-font-size:15px; -fx-font-weight:700;" +
                       " -fx-padding:14; -fx-background-radius:12; -fx-cursor:hand;" +
                       " -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.35),14,0,0,4);";
        String btnSh = "-fx-background-color:#2A6AE8; -fx-text-fill:white; -fx-font-size:15px; -fx-font-weight:700;" +
                       " -fx-padding:14; -fx-background-radius:12; -fx-cursor:hand;" +
                       " -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.55),18,0,0,5);";
        btnLogin.setStyle(btnSn);
        btnLogin.setOnMouseEntered(e -> btnLogin.setStyle(btnSh));
        btnLogin.setOnMouseExited(e  -> btnLogin.setStyle(btnSn));

        ProgressIndicator loader = new ProgressIndicator();
        loader.setStyle("-fx-progress-color:#3D7EFF;"); loader.setPrefSize(22,22); loader.setVisible(false);

        Label errLabel = new Label("");
        errLabel.setStyle("-fx-font-size:12px; -fx-text-fill:#DC2626; -fx-font-weight:700; -fx-padding:6 0 0 0;");

        HBox btnRow = new HBox(10, btnLogin, loader);
        btnRow.setAlignment(Pos.CENTER_LEFT); HBox.setHgrow(btnLogin, Priority.ALWAYS);

        Region sp1 = new Region(); sp1.setMinHeight(8);
        Region sp2 = new Region(); sp2.setMinHeight(14);
        Region sp3 = new Region(); sp3.setMinHeight(14);
        Region sp4 = new Region(); sp4.setMinHeight(6);

        Runnable doLogin = () -> {
            String em = champEmail.getText().trim(), pw = champMdp.getText();
            if (em.isEmpty() || pw.isEmpty()) { errLabel.setText("⚠️  Veuillez remplir tous les champs"); return; }
            loader.setVisible(true); btnLogin.setDisable(true); errLabel.setText("");
            new Thread(() -> {
                Utilisateur user = app.verifierConnexion(em, pw);
                Platform.runLater(() -> {
                    loader.setVisible(false); btnLogin.setDisable(false);
                    if (user != null) {
                        UserSession.getInstance().setUtilisateurConnecte(user);
                        app.logConnexion(user.getId());
                        app.afficherDashboard();
                    } else {
                        errLabel.setText("❌  Email ou mot de passe incorrect");
                        shakeField(champEmail); shakeField(champMdp);
                    }
                });
            }).start();
        };
        btnLogin.setOnAction(e -> doLogin.run());
        champMdp.setOnAction(e -> doLogin.run());
        champEmail.setOnAction(e -> champMdp.requestFocus());

        pane.getChildren().addAll(connLabel, subLabel, demoLbl, sp1, demoBtns, sp2,
                                  lblE, champEmail, sp3, lblP, champMdp, sp4, optRow, btnRow, errLabel);
        VBox.setVgrow(pane, Priority.ALWAYS);
        return pane;
    }

    // ════ UTILITAIRES ════
    private void styleField(TextField f) {
        String sn = "-fx-background-color:#FFFFFF; -fx-text-fill:#0D1E3D; -fx-prompt-text-fill:#B0C4E8;" +
                    " -fx-font-size:14px; -fx-padding:13 16; -fx-background-radius:12;" +
                    " -fx-border-color:#C2D4F8; -fx-border-radius:12; -fx-border-width:1.5;";
        String sf = "-fx-background-color:#FFFFFF; -fx-text-fill:#0D1E3D; -fx-prompt-text-fill:#B0C4E8;" +
                    " -fx-font-size:14px; -fx-padding:13 16; -fx-background-radius:12;" +
                    " -fx-border-color:#3D7EFF; -fx-border-radius:12; -fx-border-width:2;" +
                    " -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.18),10,0,0,0);";
        f.setStyle(sn);
        f.focusedProperty().addListener((obs, o, n) -> f.setStyle(n ? sf : sn));
    }

    private Label fieldLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size:9px; -fx-font-weight:800; -fx-text-fill:#3D7EFF; -fx-letter-spacing:1.5px; -fx-padding:10 0 5 2;");
        return l;
    }

    private Circle glow(double x, double y, double r, String hex, double opacity) {
        Circle c = new Circle(x, y, r);
        c.setFill(Color.web(hex, opacity)); c.setStroke(Color.TRANSPARENT);
        return c;
    }

    private void animateFloat(Circle c, double from, double to, double secs) {
        TranslateTransition t = new TranslateTransition(Duration.seconds(secs), c);
        t.setFromY(from); t.setToY(to); t.setAutoReverse(true);
        t.setCycleCount(Timeline.INDEFINITE); t.setInterpolator(Interpolator.EASE_BOTH); t.play();
    }

    private void shakeField(TextField f) {
        TranslateTransition t = new TranslateTransition(Duration.millis(55), f);
        t.setFromX(-8); t.setToX(8); t.setCycleCount(4); t.setAutoReverse(true);
        t.setOnFinished(e -> f.setTranslateX(0)); t.play();
    }
}
