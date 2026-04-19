package com.univ.univscheduler;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * UNIV-SCHEDULER — NotificationsPage
 *
 * Centre de notifications complet :
 *  - Filtres par type (Tout / Non lus / Info / Succès / Alertes / Erreurs)
 *  - Groupement par date (Aujourd'hui / Antérieures)
 *  - Actions par notification (marquer lu, supprimer)
 *  - Actions globales (tout marquer lu, tout supprimer)
 *  - Animations d'entrée décalées
 *  - Compteur temps réel
 *  - Envoi de notification aux gestionnaires (bouton admin)
 */
public class NotificationsPage {

    private final Utilisateur user;
    private VBox  listContainer;
    private Label compteurLabel;
    private String filtreActif = "TOUT";
    private List<NotificationService.Notification> allNotifs;
    private ScheduledExecutorService refreshTimer;
    private HBox filtreBar;

    public NotificationsPage(Utilisateur user) {
        this.user = user;
    }

    public Node build() {
        VBox page = new VBox(0);
        page.setStyle("-fx-background-color:" + Theme.BG + ";");

        page.getChildren().addAll(buildHeader(), buildFiltres());

        Region sep = new Region();
        sep.setMinHeight(1);
        sep.setMaxWidth(Double.MAX_VALUE);
        sep.setStyle("-fx-background-color:" + Theme.BORDER + ";");
        page.getChildren().add(sep);

        listContainer = new VBox(0);
        listContainer.setStyle("-fx-background-color:" + Theme.BG + ";");

        ScrollPane scroll = new ScrollPane(listContainer);
        scroll.setStyle(Theme.scrollPane());
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        page.getChildren().add(scroll);

        charger();
        startAutoRefresh();
        return page;
    }

    // ════ HEADER ════
    private HBox buildHeader() {
        HBox hdr = new HBox(14);
        hdr.setAlignment(Pos.CENTER_LEFT);
        hdr.setPadding(new Insets(28, 34, 18, 34));

        VBox left = new VBox(4);
        HBox titleRow = new HBox(10);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label ico = new Label("🔔");
        ico.setStyle("-fx-font-size:24px;");
        Label title = new Label("Notifications");
        title.setStyle(Theme.title(20));
        compteurLabel = new Label("chargement…");
        compteurLabel.setStyle("-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + Theme.ACCENT +
            "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 10; -fx-background-radius:20; -fx-border-color:rgba(61,126,255,0.3); -fx-border-radius:20; -fx-border-width:1;");
        titleRow.getChildren().addAll(ico, title, compteurLabel);

        Label sub = new Label("Toutes vos notifications en temps réel — rafraîchissement toutes les 20s");
        sub.setStyle(Theme.subtitle());
        left.getChildren().addAll(titleRow, sub);
        HBox.setHgrow(left, Priority.ALWAYS);

        // Actions globales
        Button btnRefresh = buildIconBtn("🔄", "Rafraîchir");
        btnRefresh.setOnAction(e -> charger());

        Button btnTousLus = new Button("✅  Tout marquer lu");
        btnTousLus.setStyle(Theme.btnGhost());
        Theme.applyHover(btnTousLus, Theme.btnGhost(), Theme.btnGhostHover());
        btnTousLus.setOnAction(e -> {
            NotificationService.marquerTousLus(user.getId());
            charger();
        });

        Button btnSupAll = new Button("🗑️  Vider");
        String ds  = "-fx-background-color:rgba(255,71,87,0.10); -fx-text-fill:" + Theme.RED + "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:9 14; -fx-background-radius:10; -fx-cursor:hand; -fx-border-color:rgba(255,71,87,0.3); -fx-border-radius:10; -fx-border-width:1;";
        String dsh = "-fx-background-color:rgba(255,71,87,0.22); -fx-text-fill:" + Theme.RED + "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:9 14; -fx-background-radius:10; -fx-cursor:hand; -fx-border-color:rgba(255,71,87,0.55); -fx-border-radius:10; -fx-border-width:1;";
        btnSupAll.setStyle(ds);
        Theme.applyHover(btnSupAll, ds, dsh);
        btnSupAll.setOnAction(e -> {
            Alert dlg = new Alert(Alert.AlertType.CONFIRMATION, "Supprimer toutes vos notifications ?");
            dlg.setHeaderText(null);
            dlg.showAndWait().filter(r -> r == ButtonType.OK).ifPresent(r -> {
                NotificationService.supprimerTous(user.getId());
                charger();
            });
        });

        hdr.getChildren().addAll(left, btnRefresh, btnTousLus, btnSupAll);

        // Bouton envoi broadcast (admin/gestionnaire uniquement)
        if (user.isAdmin() || user.isGestionnaire()) {
            Button btnBroadcast = new Button("📢  Envoyer à tous");
            btnBroadcast.setStyle("-fx-background-color:rgba(192,132,252,0.12); -fx-text-fill:" + Theme.ACCENT4 +
                "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:9 14; -fx-background-radius:10; -fx-cursor:hand; -fx-border-color:rgba(192,132,252,0.3); -fx-border-radius:10; -fx-border-width:1;");
            btnBroadcast.setOnAction(e -> showBroadcastDialog());
            hdr.getChildren().add(btnBroadcast);
        }

        return hdr;
    }

    // ════ FILTRES ════
    private HBox buildFiltres() {
        filtreBar = new HBox(8);
        filtreBar.setAlignment(Pos.CENTER_LEFT);
        filtreBar.setPadding(new Insets(0, 34, 14, 34));

        String[][] configs = {
            {"TOUT",          "Tout",       Theme.ACCENT},
            {"NON_LU",        "Non lus",    Theme.ACCENT2},
            {"INFO",          "ℹ️  Info",   Theme.ACCENT},
            {"SUCCES",        "✅  Succès", Theme.GREEN},
            {"AVERTISSEMENT", "⚠️  Alertes",Theme.ACCENT3},
            {"ERREUR",        "❌  Erreurs",Theme.RED},
        };

        for (String[] cfg : configs) {
            Button btn = new Button(cfg[1]);
            btn.setUserData(cfg[0]);
            styleFiltreBtn(btn, cfg[0], cfg[2]);
            btn.setOnAction(e -> {
                filtreActif = cfg[0];
                // Re-styler tous les boutons
                for (Node n : filtreBar.getChildren()) {
                    if (n instanceof Button b) {
                        String key = (String) b.getUserData();
                        String col = colorForKey(configs, key);
                        styleFiltreBtn(b, key, col);
                    }
                }
                afficher(filtered());
            });
            filtreBar.getChildren().add(btn);
        }
        return filtreBar;
    }

    private String colorForKey(String[][] configs, String key) {
        for (String[] c : configs) if (c[0].equals(key)) return c[2];
        return Theme.ACCENT;
    }

    private void styleFiltreBtn(Button b, String key, String color) {
        boolean active = key.equals(filtreActif);
        if (active) {
            b.setStyle("-fx-background-color:rgba(" + rgb(color) + ",0.18); -fx-text-fill:" + color +
                "; -fx-font-size:12px; -fx-font-weight:700; -fx-padding:7 16; -fx-background-radius:20; " +
                "-fx-cursor:hand; -fx-border-color:" + color + "; -fx-border-radius:20; -fx-border-width:1.5;");
        } else {
            b.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT2 +
                "; -fx-font-size:12px; -fx-font-weight:600; -fx-padding:7 16; -fx-background-radius:20; " +
                "-fx-cursor:hand; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:20; -fx-border-width:1;");
        }
    }

    // ════ CHARGEMENT ════
    private void charger() {
        ProgressIndicator spin = new ProgressIndicator();
        spin.setStyle("-fx-progress-color:" + Theme.ACCENT + ";");
        spin.setPrefSize(30, 30);
        VBox sBox = new VBox(spin); sBox.setAlignment(Pos.CENTER); sBox.setPadding(new Insets(60));
        listContainer.getChildren().setAll(sBox);

        new Thread(() -> {
            allNotifs = NotificationService.charger(user.getId());
            long nonLus = allNotifs.stream().filter(n -> !n.lu).count();
            Platform.runLater(() -> {
                updateCompteur((int) nonLus);
                afficher(filtered());
                // Mettre à jour le badge global
                NotificationService.forceRefresh(user.getId());
            });
        }, "notif-charger").start();
    }

    private List<NotificationService.Notification> filtered() {
        if (allNotifs == null) return List.of();
        return switch (filtreActif) {
            case "NON_LU"        -> allNotifs.stream().filter(n -> !n.lu).collect(Collectors.toList());
            case "INFO","SUCCES","AVERTISSEMENT","ERREUR" ->
                allNotifs.stream().filter(n -> filtreActif.equals(n.type)).collect(Collectors.toList());
            default              -> allNotifs;
        };
    }

    private void updateCompteur(int nonLus) {
        if (nonLus > 0) {
            compteurLabel.setText(nonLus + " non lu" + (nonLus > 1 ? "s" : ""));
            compteurLabel.setStyle("-fx-background-color:rgba(255,71,87,0.12); -fx-text-fill:" + Theme.RED +
                "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 10; -fx-background-radius:20; -fx-border-color:rgba(255,71,87,0.3); -fx-border-radius:20; -fx-border-width:1;");
        } else {
            compteurLabel.setText("Tout à jour ✓");
            compteurLabel.setStyle("-fx-background-color:rgba(0,200,150,0.10); -fx-text-fill:" + Theme.GREEN +
                "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 10; -fx-background-radius:20; -fx-border-color:rgba(0,200,150,0.3); -fx-border-radius:20; -fx-border-width:1;");
        }
    }

    // ════ AFFICHAGE ════
    private void afficher(List<NotificationService.Notification> list) {
        listContainer.getChildren().clear();

        if (list.isEmpty()) {
            listContainer.getChildren().add(buildEmpty());
            return;
        }

        String todayPrefix = java.time.LocalDate.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        // Groupes
        List<NotificationService.Notification> today  = list.stream().filter(n -> n.createdAt != null && n.createdAt.startsWith(todayPrefix)).collect(Collectors.toList());
        List<NotificationService.Notification> before = list.stream().filter(n -> n.createdAt == null || !n.createdAt.startsWith(todayPrefix)).collect(Collectors.toList());

        int anim = 0;
        if (!today.isEmpty()) {
            listContainer.getChildren().add(sectionLabel("AUJOURD'HUI — " + today.size() + " notification" + (today.size() > 1 ? "s" : "")));
            for (var n : today) addCard(n, anim++);
        }
        if (!before.isEmpty()) {
            listContainer.getChildren().add(sectionLabel("ANTÉRIEURES — " + before.size() + " notification" + (before.size() > 1 ? "s" : "")));
            for (var n : before) addCard(n, anim++);
        }

        Label footer = new Label(list.size() + " notification" + (list.size() > 1 ? "s" : "") + " affichée" + (list.size() > 1 ? "s" : ""));
        footer.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:14 34;");
        listContainer.getChildren().add(footer);
    }

    private Label sectionLabel(String text) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setStyle("-fx-font-size:10px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT3 +
            "; -fx-padding:14 34 6 34; -fx-letter-spacing:1; " +
            "-fx-border-color:transparent transparent " + Theme.BORDER + " transparent; -fx-border-width:0 0 1 0;");
        return l;
    }

    private void addCard(NotificationService.Notification n, int i) {
        HBox card = buildCard(n);
        card.setOpacity(0);
        card.setTranslateY(10);
        listContainer.getChildren().add(card);

        PauseTransition delay = new PauseTransition(Duration.millis(i * 35));
        delay.setOnFinished(ev -> {
            FadeTransition ft = new FadeTransition(Duration.millis(220), card);
            ft.setToValue(1);
            TranslateTransition tt = new TranslateTransition(Duration.millis(220), card);
            tt.setToY(0);
            tt.setInterpolator(Interpolator.EASE_OUT);
            new ParallelTransition(ft, tt).play();
        });
        delay.play();
    }

    // ════ CARTE ════
    private HBox buildCard(NotificationService.Notification n) {
        HBox card = new HBox(14);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14, 34, 14, 34));
        card.setMaxWidth(Double.MAX_VALUE);

        String bgN = n.lu ? "-fx-background-color:transparent;" : "-fx-background-color:" + n.couleurBg() + ";";
        String bgH = "-fx-background-color:" + Theme.SURFACE2 + ";";
        String bdr = " -fx-border-color:transparent transparent " + Theme.BORDER + " transparent; -fx-border-width:0 0 1 0;";

        card.setStyle(bgN + bdr);
        card.setOnMouseEntered(e -> card.setStyle(bgH + bdr));
        card.setOnMouseExited(e -> card.setStyle(bgN + bdr));

        // Point non-lu
        Region dot = new Region();
        dot.setMinSize(8, 8); dot.setMaxSize(8, 8);
        if (!n.lu) {
            dot.setStyle("-fx-background-color:" + n.couleur() + "; -fx-background-radius:50;");
            ScaleTransition st = new ScaleTransition(Duration.millis(800), dot);
            st.setFromX(0.7); st.setToX(1.2); st.setFromY(0.7); st.setToY(1.2);
            st.setCycleCount(Animation.INDEFINITE); st.setAutoReverse(true); st.play();
        } else {
            dot.setStyle("-fx-background-color:transparent;");
        }

        // Icône
        Label ico = new Label(n.emoji());
        ico.setStyle("-fx-font-size:18px; -fx-min-width:40; -fx-min-height:40; -fx-max-width:40; -fx-max-height:40; " +
            "-fx-alignment:CENTER; -fx-background-color:" + n.couleurBg() + "; -fx-background-radius:12; " +
            "-fx-border-color:rgba(" + rgb(n.couleur()) + ",0.3); -fx-border-radius:12; -fx-border-width:1;");

        // Texte
        VBox content = new VBox(4);
        HBox.setHgrow(content, Priority.ALWAYS);

        HBox titleRow = new HBox(8);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label titre = new Label(n.titre);
        titre.setStyle("-fx-font-size:13px; -fx-font-weight:" + (n.lu ? "600" : "700") +
            "; -fx-text-fill:" + (n.lu ? Theme.TEXT2 : Theme.TEXT) + ";");

        Label typeBadge = new Label(n.type);
        typeBadge.setStyle("-fx-background-color:rgba(" + rgb(n.couleur()) + ",0.12); -fx-text-fill:" + n.couleur() +
            "; -fx-font-size:9px; -fx-font-weight:700; -fx-padding:2 7; -fx-background-radius:8;");

        titleRow.getChildren().addAll(titre, typeBadge);
        if (!n.lu) {
            Label nb = new Label("NOUVEAU");
            nb.setStyle("-fx-background-color:" + n.couleur() + "; -fx-text-fill:white; -fx-font-size:8px; -fx-font-weight:700; -fx-padding:2 7; -fx-background-radius:8;");
            titleRow.getChildren().add(nb);
        }

        Label msg = new Label(n.message != null ? n.message : "");
        msg.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-wrap-text:true;");
        msg.setMaxWidth(640);

        Label time = new Label("🕐  " + (n.createdAt != null ? n.createdAt : "à l'instant"));
        time.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");

        content.getChildren().addAll(titleRow, msg, time);

        // Actions
        VBox actions = new VBox(6);
        actions.setAlignment(Pos.CENTER);

        if (!n.lu) {
            Button btnLu = new Button("✓ Lu");
            btnLu.setStyle("-fx-background-color:rgba(0,200,150,0.10); -fx-text-fill:" + Theme.GREEN +
                "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:5 10; -fx-background-radius:8; " +
                "-fx-cursor:hand; -fx-border-color:rgba(0,200,150,0.3); -fx-border-radius:8; -fx-border-width:1;");
            btnLu.setOnAction(e -> {
                NotificationService.marquerLu(n.id);
                n.lu = true;
                charger();
            });
            actions.getChildren().add(btnLu);
        }

        Button btnDel = new Button("✕");
        btnDel.setTooltip(new Tooltip("Supprimer"));
        btnDel.setStyle("-fx-background-color:rgba(255,71,87,0.07); -fx-text-fill:" + Theme.RED +
            "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:5 9; -fx-background-radius:8; " +
            "-fx-cursor:hand; -fx-border-color:rgba(255,71,87,0.2); -fx-border-radius:8; -fx-border-width:1;");
        btnDel.setOnAction(e -> {
            NotificationService.supprimer(n.id);
            allNotifs.remove(n);
            afficher(filtered());
        });
        actions.getChildren().add(btnDel);

        card.getChildren().addAll(dot, ico, content, actions);
        return card;
    }

    // ════ ÉTAT VIDE ════
    private VBox buildEmpty() {
        VBox box = new VBox(14);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(80));
        Label ico = new Label("🔕");
        ico.setStyle("-fx-font-size:50px;");
        Label t = new Label("Aucune notification");
        t.setStyle("-fx-font-size:18px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT2 + ";");
        Label s = new Label("Tout est à jour. Les nouvelles notifications apparaîtront ici automatiquement.");
        s.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + ";");
        box.getChildren().addAll(ico, t, s);
        return box;
    }

    // ════ DIALOG BROADCAST ════
    private void showBroadcastDialog() {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("📢 Envoyer une notification à tous");
        dlg.setHeaderText(null);
        dlg.getDialogPane().setStyle("-fx-background-color:" + Theme.SURFACE + ";");

        TextField fTitre = new TextField();
        fTitre.setPromptText("Titre de la notification…");
        Theme.applyFieldFocus(fTitre);

        TextArea fMsg = new TextArea();
        fMsg.setPromptText("Message…");
        fMsg.setPrefRowCount(3);
        fMsg.setStyle(Theme.field() + " -fx-font-size:13px;");
        fMsg.setWrapText(true);

        ComboBox<String> fType = new ComboBox<>();
        fType.getItems().addAll("INFO", "SUCCES", "AVERTISSEMENT", "ERREUR");
        fType.setValue("INFO");
        fType.setStyle(Theme.field());

        VBox form = new VBox(10,
            new Label("Titre") {{ setStyle(Theme.label()); }}, fTitre,
            new Label("Message") {{ setStyle(Theme.label()); }}, fMsg,
            new Label("Type") {{ setStyle(Theme.label()); }}, fType
        );
        form.setPadding(new Insets(16));

        dlg.getDialogPane().setContent(form);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Button okBtn = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        okBtn.setText("📢 Envoyer");
        okBtn.setStyle(Theme.btnPrimary());

        dlg.showAndWait().filter(r -> r == ButtonType.OK).ifPresent(r -> {
            String titre = fTitre.getText().trim();
            String msg   = fMsg.getText().trim();
            String type  = fType.getValue();
            if (titre.isBlank() || msg.isBlank()) {
                new Alert(Alert.AlertType.WARNING, "Veuillez remplir le titre et le message.").showAndWait();
                return;
            }
            NotificationService.Type t = NotificationService.Type.valueOf(type);
            new Thread(() -> {
                NotificationService.envoyerATous(titre, msg, t);
                Platform.runLater(() -> {
                    new Alert(Alert.AlertType.INFORMATION, "Notification envoyée à tous les utilisateurs !").showAndWait();
                    charger();
                });
            }).start();
        });
    }

    // ════ AUTO-REFRESH ════
    private void startAutoRefresh() {
        stopAutoRefresh();
        refreshTimer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "notif-auto-refresh");
            t.setDaemon(true);
            return t;
        });
        refreshTimer.scheduleAtFixedRate(
            () -> Platform.runLater(this::charger),
            20, 20, TimeUnit.SECONDS
        );
    }

    public void stopAutoRefresh() {
        if (refreshTimer != null && !refreshTimer.isShutdown()) refreshTimer.shutdownNow();
    }

    // ════ UTILS ════
    private String rgb(String hex) {
        if (hex == null || hex.length() < 7) return "61,126,255";
        hex = hex.replace("#", "");
        try {
            return Integer.parseInt(hex.substring(0,2),16) + "," +
                   Integer.parseInt(hex.substring(2,4),16) + "," +
                   Integer.parseInt(hex.substring(4,6),16);
        } catch (Exception e) { return "61,126,255"; }
    }

    private Button buildIconBtn(String ico, String tip) {
        Button b = new Button(ico);
        b.setStyle(Theme.btnGhost() + " -fx-font-size:14px; -fx-padding:7 11;");
        Theme.applyHover(b, Theme.btnGhost(), Theme.btnGhostHover());
        b.setTooltip(new Tooltip(tip));
        return b;
    }
}
