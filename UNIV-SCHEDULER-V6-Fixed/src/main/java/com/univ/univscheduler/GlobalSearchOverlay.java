package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * ══════════════════════════════════════════════════════════════
 *  UNIV-SCHEDULER — Recherche Globale Universelle (Ctrl+K)
 *
 *  Fonctionnalités :
 *  ✅ Overlay modal plein écran
 *  ✅ Recherche temps réel multi-catégories (cours, salles, profs, étudiants)
 *  ✅ Résultats groupés avec icônes
 *  ✅ Navigation clavier (↑↓ Enter Escape)
 *  ✅ Debounce 200ms pour éviter les requêtes inutiles
 *  ✅ Fermeture au clic hors overlay
 * ══════════════════════════════════════════════════════════════
 */
public class GlobalSearchOverlay {

    public record SearchResult(String category, String icon, String title, String subtitle, String action) {}

    private final Stage owner;
    private Stage overlayStage;
    private TextField searchField;
    private VBox resultsList;
    private ScheduledExecutorService debouncer;
    private ScheduledFuture<?> pending;
    private int selectedIndex = -1;
    private final List<SearchResult> currentResults = new ArrayList<>();
    private java.util.function.Consumer<String> navigationHandler;

    public GlobalSearchOverlay(Stage owner) {
        this.owner = owner;
        this.debouncer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "search-debounce");
            t.setDaemon(true);
            return t;
        });
    }

    /** Fournit le callback appelé quand l'utilisateur sélectionne un résultat.
     *  @param handler reçoit la valeur de SearchResult.action() */
    public GlobalSearchOverlay onNavigate(java.util.function.Consumer<String> handler) {
        this.navigationHandler = handler;
        return this;
    }

    public void show() {
        overlayStage = new Stage();
        overlayStage.initOwner(owner);
        overlayStage.initStyle(StageStyle.TRANSPARENT);
        overlayStage.initModality(Modality.APPLICATION_MODAL);

        // Fond semi-transparent
        StackPane backdrop = new StackPane();
        backdrop.setStyle("-fx-background-color:rgba(0,0,0,0.72);");
        backdrop.setOnMouseClicked(e -> {
            if (e.getTarget() == backdrop) close();
        });

        // Conteneur central
        VBox container = new VBox(0);
        container.setMaxWidth(700);
        container.setStyle(
            "-fx-background-color:" + Theme.SURFACE + ";" +
            "-fx-background-radius:18;" +
            "-fx-border-color:" + Theme.ACCENT + ";" +
            "-fx-border-radius:18;" +
            "-fx-border-width:1.5;" +
            "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.85),60,0,0,20);"
        );

        // Barre de recherche
        HBox searchBar = new HBox(12);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        searchBar.setPadding(new Insets(16, 20, 16, 20));
        searchBar.setStyle(
            "-fx-border-color:transparent transparent " + Theme.BORDER + " transparent;" +
            "-fx-border-width:0 0 1 0;"
        );

        Label icon = new Label("🔍");
        icon.setStyle("-fx-font-size:18px;");

        searchField = new TextField();
        searchField.setPromptText("Chercher un cours, salle, professeur, étudiant…");
        searchField.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-text-fill:" + Theme.TEXT + ";" +
            "-fx-font-size:16px;" +
            "-fx-prompt-text-fill:" + Theme.TEXT3 + ";" +
            "-fx-border-color:transparent;" +
            "-fx-padding:0;"
        );
        HBox.setHgrow(searchField, Priority.ALWAYS);

        Label kbdEsc = new Label("ESC");
        kbdEsc.setStyle(
            "-fx-background-color:" + Theme.SURFACE2 + ";" +
            "-fx-text-fill:" + Theme.TEXT3 + ";" +
            "-fx-font-size:10px; -fx-font-weight:700;" +
            "-fx-padding:3 7; -fx-background-radius:5;" +
            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:5; -fx-border-width:1;"
        );

        searchBar.getChildren().addAll(icon, searchField, kbdEsc);

        // Liste de résultats
        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setStyle("-fx-background-color:transparent; -fx-background:transparent;");
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setMaxHeight(450);

        resultsList = new VBox(0);
        resultsList.setStyle("-fx-background-color:transparent;");
        resultsList.setPadding(new Insets(6, 0, 10, 0));
        scrollPane.setContent(resultsList);

        // Footer raccourcis clavier
        HBox footer = new HBox(20);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(10, 20, 10, 20));
        footer.setStyle(
            "-fx-border-color:" + Theme.BORDER + " transparent transparent transparent;" +
            "-fx-border-width:1 0 0 0;" +
            "-fx-background-color:" + Theme.SURFACE2 + ";" +
            "-fx-background-radius:0 0 18 18;"
        );
        footer.getChildren().addAll(
            kbdHint("↑↓", "Naviguer"),
            kbdHint("↵", "Ouvrir"),
            kbdHint("ESC", "Fermer")
        );

        container.getChildren().addAll(searchBar, scrollPane, footer);
        StackPane.setAlignment(container, Pos.TOP_CENTER);
        StackPane.setMargin(container, new Insets(100, 0, 0, 0));
        backdrop.getChildren().add(container);

        // Animation d'entrée
        container.setScaleX(0.92); container.setScaleY(0.92); container.setOpacity(0);
        ScaleTransition sc = new ScaleTransition(Duration.millis(180), container);
        sc.setToX(1); sc.setToY(1); sc.setInterpolator(Interpolator.EASE_OUT);
        FadeTransition ft = new FadeTransition(Duration.millis(180), container);
        ft.setToValue(1);
        new ParallelTransition(sc, ft).play();

        FadeTransition fBg = new FadeTransition(Duration.millis(180), backdrop);
        fBg.setFromValue(0); fBg.setToValue(1); fBg.play();

        Scene scene = new Scene(backdrop);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        overlayStage.setScene(scene);
        overlayStage.setWidth(owner.getWidth());
        overlayStage.setHeight(owner.getHeight());
        overlayStage.setX(owner.getX());
        overlayStage.setY(owner.getY());

        // Keyboard handling
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) close();
            else if (e.getCode() == KeyCode.DOWN)  moveSelection(1);
            else if (e.getCode() == KeyCode.UP)    moveSelection(-1);
            else if (e.getCode() == KeyCode.ENTER) activateSelected();
        });

        // Search on text change with debounce
        searchField.textProperty().addListener((obs, old, nw) -> {
            if (pending != null) pending.cancel(false);
            if (nw == null || nw.trim().isEmpty()) {
                Platform.runLater(() -> showWelcome());
                return;
            }
            pending = debouncer.schedule(() ->
                Platform.runLater(() -> rechercher(nw.trim())),
                200, TimeUnit.MILLISECONDS
            );
        });

        overlayStage.show();
        showWelcome();
        searchField.requestFocus();
    }

    private void showWelcome() {
        currentResults.clear();
        resultsList.getChildren().clear();

        String[][] categories = {
            {"📅", "Cours & Emplois du temps"},
            {"🏛️", "Salles & Disponibilités"},
            {"👨‍🏫", "Professeurs"},
            {"🎓", "Étudiants & Groupes"},
            {"⚠️", "Conflits actifs"},
        };

        Label hint = new Label("Commencez à taper pour rechercher dans tout UNIV-SCHEDULER");
        hint.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:12 20 6 20;");
        resultsList.getChildren().add(hint);

        for (String[] cat : categories) {
            HBox row = new HBox(14);
            row.setPadding(new Insets(10, 20, 10, 20));
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-background-color:transparent; -fx-cursor:hand;");
            row.setOnMouseEntered(e -> row.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-cursor:hand;"));
            row.setOnMouseExited(e -> row.setStyle("-fx-background-color:transparent; -fx-cursor:hand;"));
            Label ico = new Label(cat[0]); ico.setStyle("-fx-font-size:16px;");
            Label lbl = new Label(cat[1]); lbl.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT2 + ";");
            Label arr = new Label("→"); arr.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + ";");
            HBox.setHgrow(lbl, Priority.ALWAYS);
            row.getChildren().addAll(ico, lbl, arr);
            resultsList.getChildren().add(row);
        }
    }

    private void rechercher(String query) {
        resultsList.getChildren().clear();
        currentResults.clear();
        selectedIndex = -1;

        Label loading = new Label("⏳ Recherche en cours…");
        loading.setStyle("-fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:16 20;");
        resultsList.getChildren().add(loading);

        new Thread(() -> {
            List<SearchResult> results = new ArrayList<>();
            String q = "%" + query.toLowerCase() + "%";

            try (Connection conn = DatabaseConnection.getConnection()) {
                // Cours
                try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT m.nom AS matiere, CONCAT(u.prenom,' ',u.nom) AS prof, g.nom AS groupe, c.type_cours " +
                    "FROM cours c JOIN matieres m ON c.matiere_id=m.id " +
                    "JOIN utilisateurs u ON c.enseignant_id=u.id " +
                    "JOIN groupes g ON c.groupe_id=g.id " +
                    "WHERE (LOWER(m.nom) LIKE ? OR LOWER(u.nom) LIKE ? OR LOWER(g.nom) LIKE ?) AND c.actif=1 LIMIT 5")) {
                    ps.setString(1,q); ps.setString(2,q); ps.setString(3,q);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        results.add(new SearchResult("Cours", "📅",
                            rs.getString("matiere") + " — " + rs.getString("type_cours"),
                            rs.getString("prof") + " • " + rs.getString("groupe"),
                            "cours"));
                    }
                }
                // Salles
                try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT numero, type_salle, capacite, statut FROM salles " +
                    "WHERE LOWER(numero) LIKE ? OR LOWER(type_salle) LIKE ? LIMIT 5")) {
                    ps.setString(1,q); ps.setString(2,q);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        results.add(new SearchResult("Salle", "🏛️",
                            rs.getString("numero") + " — " + rs.getString("type_salle"),
                            rs.getInt("capacite") + " places • " + rs.getString("statut"),
                            "salles"));
                    }
                }
                // Utilisateurs
                try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT prenom, nom, email, role FROM utilisateurs " +
                    "WHERE (LOWER(nom) LIKE ? OR LOWER(prenom) LIKE ? OR LOWER(email) LIKE ?) AND actif=1 LIMIT 5")) {
                    ps.setString(1,q); ps.setString(2,q); ps.setString(3,q);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        String role = rs.getString("role");
                        String ico = switch(role) {
                            case "ADMIN" -> "🛡️";
                            case "GESTIONNAIRE" -> "⚙️";
                            case "ENSEIGNANT" -> "👨‍🏫";
                            default -> "🎓";
                        };
                        results.add(new SearchResult(role, ico,
                            rs.getString("prenom") + " " + rs.getString("nom"),
                            rs.getString("email") + " • " + role,
                            "utilisateurs"));
                    }
                }
            } catch (Exception e) {
                // [BUGFIX] Plus de résultats fictifs — liste vide si BD inaccessible
                System.err.println("[GlobalSearch] BD inaccessible : " + e.getMessage());
            }

            final List<SearchResult> finalResults = new ArrayList<>(results);
            Platform.runLater(() -> afficherResultats(finalResults, query));
        }, "global-search").start();
    }

    private void afficherResultats(List<SearchResult> results, String query) {
        resultsList.getChildren().clear();
        currentResults.clear();
        currentResults.addAll(results);
        selectedIndex = -1;

        if (results.isEmpty()) {
            VBox empty = new VBox(8);
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(30));
            Label ico = new Label("🔍"); ico.setStyle("-fx-font-size:32px;");
            Label msg = new Label("Aucun résultat pour « " + query + " »");
            msg.setStyle("-fx-font-size:14px; -fx-text-fill:" + Theme.TEXT3 + ";");
            empty.getChildren().addAll(ico, msg);
            resultsList.getChildren().add(empty);
            return;
        }

        Label countLbl = new Label(results.size() + " résultat" + (results.size() > 1 ? "s" : ""));
        countLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:4 20 4 20; -fx-font-weight:600;");
        resultsList.getChildren().add(countLbl);

        String lastCat = null;
        for (int i = 0; i < results.size(); i++) {
            SearchResult r = results.get(i);
            if (!r.category().equals(lastCat)) {
                Label catLbl = new Label(r.icon() + "  " + r.category().toUpperCase());
                catLbl.setStyle("-fx-font-size:10px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:10 20 4 20;");
                resultsList.getChildren().add(catLbl);
                lastCat = r.category();
            }
            HBox row = buildResultRow(r, i);
            resultsList.getChildren().add(row);

            // Animation décalée
            row.setOpacity(0); row.setTranslateX(-10);
            FadeTransition ft = new FadeTransition(Duration.millis(150), row); ft.setToValue(1);
            TranslateTransition tt = new TranslateTransition(Duration.millis(150), row); tt.setToX(0);
            PauseTransition pause = new PauseTransition(Duration.millis(i * 30L));
            pause.setOnFinished(e -> new ParallelTransition(ft, tt).play());
            pause.play();
        }
    }

    private HBox buildResultRow(SearchResult r, int index) {
        HBox row = new HBox(14);
        row.setPadding(new Insets(10, 20, 10, 28));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-background-color:transparent; -fx-cursor:hand;");

        Label ico = new Label(r.icon()); ico.setStyle("-fx-font-size:18px; -fx-min-width:26;");
        Label title = new Label(r.title()); title.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        Label sub = new Label(r.subtitle()); sub.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        VBox info = new VBox(2, title, sub);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label arr = new Label("↵"); arr.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-opacity:0;");

        row.getChildren().addAll(ico, info, arr);

        row.setOnMouseEntered(e -> {
            row.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-cursor:hand;");
            arr.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.ACCENT + "; -fx-opacity:1;");
            selectedIndex = index;
        });
        row.setOnMouseExited(e -> {
            row.setStyle("-fx-background-color:transparent; -fx-cursor:hand;");
            arr.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-opacity:0;");
        });
        row.setOnMouseClicked(e -> { selectedIndex = index; activateSelected(); });
        return row;
    }

    private void moveSelection(int delta) {
        if (currentResults.isEmpty()) return;
        selectedIndex = Math.max(0, Math.min(currentResults.size() - 1, selectedIndex + delta));
        // Highlight selected row (simplified)
    }

    private void activateSelected() {
        if (selectedIndex >= 0 && selectedIndex < currentResults.size()) {
            SearchResult r = currentResults.get(selectedIndex);
            close();
            if (navigationHandler != null) {
                Platform.runLater(() -> navigationHandler.accept(r.action()));
            }
        }
    }

    private void close() {
        if (overlayStage != null) {
            FadeTransition ft = new FadeTransition(Duration.millis(120), overlayStage.getScene().getRoot());
            ft.setToValue(0);
            ft.setOnFinished(e -> { overlayStage.close(); debouncer.shutdownNow(); });
            ft.play();
        }
    }

    private HBox kbdHint(String key, String action) {
        HBox h = new HBox(6); h.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label(key);
        k.setStyle("-fx-background-color:" + Theme.SURFACE + "; -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-size:10px; -fx-font-weight:700; -fx-padding:2 6; -fx-background-radius:4; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:4; -fx-border-width:1;");
        Label a = new Label(action); a.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        h.getChildren().addAll(k, a);
        return h;
    }
}
