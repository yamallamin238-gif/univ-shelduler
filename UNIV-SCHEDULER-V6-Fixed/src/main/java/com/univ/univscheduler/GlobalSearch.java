package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * ══════════════════════════════════════════════════════════════
 *  RECHERCHE GLOBALE — UNIV-SCHEDULER V5
 *  ✨ NOUVELLE FONCTIONNALITÉ — Spotlight-style (Ctrl+K)
 *
 *  Cherche en temps réel dans :
 *   - Cours et matières
 *   - Salles et équipements
 *   - Utilisateurs (profs, étudiants)
 *   - Réservations
 *  Résultats groupés par catégorie avec raccourcis clavier
 * ══════════════════════════════════════════════════════════════
 */
public class GlobalSearch {

    private Stage popup;
    private TextField searchField;
    private VBox resultsList;
    private ScheduledExecutorService debouncer;
    private ScheduledFuture<?> pending;
    private final HelloApplication app;
    private int selectedIndex = -1;
    private List<ResultItem> currentResults = new ArrayList<>();
    private java.util.function.Consumer<String> navigationHandler;

    public GlobalSearch(HelloApplication app) {
        this.app = app;
    }

    public GlobalSearch onNavigate(java.util.function.Consumer<String> handler) {
        this.navigationHandler = handler;
        return this;
    }

    public void show() {
        if (popup != null && popup.isShowing()) { popup.requestFocus(); return; }

        popup = new Stage(StageStyle.TRANSPARENT);
        popup.initModality(Modality.APPLICATION_MODAL);

        // ── Overlay sombre ──
        StackPane overlay = new StackPane();
        overlay.setStyle("-fx-background-color:rgba(0,0,0,0.65);");
        overlay.setOnMouseClicked(e -> { if (e.getTarget() == overlay) close(); });

        // ── Fenêtre de recherche ──
        VBox card = new VBox(0);
        card.setMaxWidth(700);
        card.setStyle(
            "-fx-background-color:" + Theme.SURFACE + ";" +
            "-fx-background-radius:18;" +
            "-fx-border-color:" + Theme.BORDER + ";" +
            "-fx-border-radius:18;" +
            "-fx-border-width:1;" +
            "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.75),60,0,0,20);"
        );

        // ── Barre de recherche ──
        HBox searchBar = new HBox(12);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        searchBar.setPadding(new Insets(16, 20, 16, 20));
        searchBar.setStyle("-fx-border-color:transparent transparent " + Theme.BORDER + " transparent; -fx-border-width:0 0 1 0;");

        Label searchIcon = new Label("🔍");
        searchIcon.setStyle("-fx-font-size:18px; -fx-opacity:0.6;");

        searchField = new TextField();
        searchField.setPromptText("Chercher cours, salle, prof, étudiant...");
        searchField.setStyle(
            "-fx-background-color:transparent;" +
            "-fx-text-fill:" + Theme.TEXT + ";" +
            "-fx-font-size:16px;" +
            "-fx-border-color:transparent;" +
            "-fx-prompt-text-fill:" + Theme.TEXT3 + ";"
        );
        HBox.setHgrow(searchField, Priority.ALWAYS);

        Label escHint = new Label("ESC pour fermer");
        escHint.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:3 8; -fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:6;");

        searchBar.getChildren().addAll(searchIcon, searchField, escHint);

        // ── Résultats ──
        resultsList = new VBox(0);
        resultsList.setPadding(new Insets(8, 0, 8, 0));

        Label hint = new Label("Commencez à taper pour chercher...");
        hint.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:20 24;");

        Label shortcutHint = new Label("↑↓ naviguer   ↵ ouvrir   ESC fermer");
        shortcutHint.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:0 20 12 20;");
        resultsList.getChildren().addAll(hint, shortcutHint);

        ScrollPane scroll = new ScrollPane(resultsList);
        scroll.setStyle(Theme.scrollPane() + "-fx-background-color:transparent;");
        scroll.setFitToWidth(true);
        scroll.setMaxHeight(420);

        card.getChildren().addAll(searchBar, scroll);
        StackPane.setAlignment(card, Pos.TOP_CENTER);
        StackPane.setMargin(card, new Insets(80, 40, 0, 40));
        overlay.getChildren().add(card);

        // ── Input handling ──
        debouncer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "search-debounce"); t.setDaemon(true); return t;
        });

        searchField.textProperty().addListener((obs, old, text) -> {
            if (pending != null) pending.cancel(false);
            if (text.trim().length() < 2) {
                Platform.runLater(this::showHint);
                return;
            }
            pending = debouncer.schedule(() -> search(text.trim()), 200, TimeUnit.MILLISECONDS);
        });

        searchField.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ESCAPE -> close();
                case DOWN   -> navigate(1);
                case UP     -> navigate(-1);
                case ENTER  -> selectCurrent();
            }
        });

        Scene scene = new Scene(overlay);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        popup.setScene(scene);

        // Taille = plein écran de la fenêtre principale
        if (app.primaryStage != null) {
            popup.setWidth(app.primaryStage.getWidth());
            popup.setHeight(app.primaryStage.getHeight());
            popup.setX(app.primaryStage.getX());
            popup.setY(app.primaryStage.getY());
        } else {
            popup.setWidth(1280); popup.setHeight(820);
        }

        popup.show();

        // Animation d'entrée
        card.setOpacity(0);
        card.setTranslateY(-20);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), card); fadeIn.setToValue(1);
        TranslateTransition slideIn = new TranslateTransition(Duration.millis(180), card); slideIn.setToY(0);
        slideIn.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(fadeIn, slideIn).play();

        searchField.requestFocus();
    }

    private void close() {
        if (debouncer != null) debouncer.shutdownNow();
        if (popup != null) popup.close();
    }

    private void showHint() {
        resultsList.getChildren().clear();
        Label hint = new Label("Commencez à taper pour chercher...");
        hint.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:20 24;");
        Label shortcutHint = new Label("↑↓ naviguer   ↵ ouvrir   ESC fermer");
        shortcutHint.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:0 20 12 20;");
        resultsList.getChildren().addAll(hint, shortcutHint);
        currentResults.clear();
        selectedIndex = -1;
    }

    private void search(String query) {
        List<ResultItem> results = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Chercher dans les cours/matières
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 'cours' AS cat, m.nom AS label, " +
                    "CONCAT(u.prenom,' ',u.nom,' — ',g.nom) AS sub, " +
                    "'📚' AS ico " +
                    "FROM cours c JOIN matieres m ON c.matiere_id=m.id " +
                    "JOIN utilisateurs u ON c.enseignant_id=u.id " +
                    "JOIN groupes g ON c.groupe_id=g.id " +
                    "WHERE m.nom LIKE ? AND c.actif=1 LIMIT 5")) {
                ps.setString(1, "%" + query + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next())
                        results.add(new ResultItem(rs.getString("ico"), rs.getString("cat"),
                            rs.getString("label"), rs.getString("sub"), "COURS"));
                }
            }
            // Chercher dans les salles
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT numero, type_salle, capacite FROM salles " +
                    "WHERE numero LIKE ? OR type_salle LIKE ? LIMIT 5")) {
                ps.setString(1, "%" + query + "%"); ps.setString(2, "%" + query + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next())
                        results.add(new ResultItem("🏛️", "salle", rs.getString("numero"),
                            rs.getString("type_salle") + " — " + rs.getInt("capacite") + " places", "SALLE"));
                }
            }
            // Chercher dans les utilisateurs
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT CONCAT(prenom,' ',nom) AS nom_complet, email, role " +
                    "FROM utilisateurs " +
                    "WHERE nom LIKE ? OR prenom LIKE ? OR email LIKE ? LIMIT 5")) {
                ps.setString(1, "%" + query + "%");
                ps.setString(2, "%" + query + "%");
                ps.setString(3, "%" + query + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String roleIcon = switch (rs.getString("role")) {
                            case "ADMIN" -> "🛡️"; case "GESTIONNAIRE" -> "⚙️";
                            case "ENSEIGNANT" -> "👨‍🏫"; case "ETUDIANT" -> "🎓"; default -> "👤";
                        };
                        results.add(new ResultItem(roleIcon, "utilisateur",
                            rs.getString("nom_complet"),
                            rs.getString("email") + " — " + rs.getString("role"), "USER"));
                    }
                }
            }
        } catch (Exception e) {
            // [BUGFIX] Plus de résultats fictifs — liste vide si BD inaccessible
            System.err.println("[GlobalSearch] BD inaccessible : " + e.getMessage());
        }

        final List<ResultItem> finalResults = results;
        Platform.runLater(() -> displayResults(finalResults, query));
    }

    private void displayResults(List<ResultItem> results, String query) {
        currentResults = results;
        selectedIndex = -1;
        resultsList.getChildren().clear();

        if (results.isEmpty()) {
            Label none = new Label("Aucun résultat pour \"" + query + "\"");
            none.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:20 24;");
            resultsList.getChildren().add(none);
            return;
        }

        // Grouper par catégorie
        Map<String, List<ResultItem>> bycat = new LinkedHashMap<>();
        for (ResultItem r : results) bycat.computeIfAbsent(r.cat, k -> new ArrayList<>()).add(r);

        String[] catLabels = {"cours", "salle", "utilisateur"};
        String[] catTitles = {"COURS & MATIÈRES", "SALLES", "UTILISATEURS"};

        for (int ci = 0; ci < catLabels.length; ci++) {
            List<ResultItem> group = bycat.get(catLabels[ci]);
            if (group == null || group.isEmpty()) continue;

            Label catLbl = new Label(catTitles[ci]);
            catLbl.setStyle("-fx-font-size:9px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT3 +
                "; -fx-padding:8 24 4 24;");
            resultsList.getChildren().add(catLbl);

            for (ResultItem item : group) {
                int idx = results.indexOf(item);
                HBox row = buildResultRow(item, idx);
                resultsList.getChildren().add(row);
            }
        }

        // Nombre de résultats
        Label countLbl = new Label(results.size() + " résultat" + (results.size() > 1 ? "s" : ""));
        countLbl.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-padding:8 24 4 24;");
        resultsList.getChildren().add(countLbl);
    }

    private HBox buildResultRow(ResultItem item, int idx) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(9, 24, 9, 24));
        row.setStyle("-fx-cursor:hand;");

        Label ico = new Label(item.icon);
        ico.setStyle("-fx-font-size:16px; -fx-min-width:26;");

        VBox txt = new VBox(2);
        HBox.setHgrow(txt, Priority.ALWAYS);
        Label lbl = new Label(item.label);
        lbl.setStyle("-fx-font-size:13px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");
        Label sub = new Label(item.sub);
        sub.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + ";");
        txt.getChildren().addAll(lbl, sub);

        Label arrow = new Label("→");
        arrow.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + ";");

        row.getChildren().addAll(ico, txt, arrow);

        row.setOnMouseEntered(e -> {
            selectedIndex = idx;
            row.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-cursor:hand;");
        });
        row.setOnMouseExited(e -> {
            if (selectedIndex != idx)
                row.setStyle("-fx-cursor:hand;");
        });
        row.setOnMouseClicked(e -> { selectedIndex = idx; navigate(0); close(); });

        return row;
    }

    private void navigate(int delta) {
        if (currentResults.isEmpty()) return;
        selectedIndex = Math.max(0, Math.min(currentResults.size()-1,
            selectedIndex == -1 && delta == 1 ? 0 : selectedIndex + delta));
        // Highlight selected
        int idx = 0;
        for (javafx.scene.Node node : resultsList.getChildren()) {
            if (node instanceof HBox row && row.getChildren().size() == 3) {
                if (idx == selectedIndex)
                    row.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-cursor:hand;");
                else
                    row.setStyle("-fx-cursor:hand;");
                idx++;
            }
        }
    }

    private void selectCurrent() {
        if (selectedIndex >= 0 && selectedIndex < currentResults.size()) {
            ResultItem item = currentResults.get(selectedIndex);
            close();
            if (navigationHandler != null) {
                // Mapper le type interne vers les mêmes clés qu'GlobalSearchOverlay
                String action = switch (item.type) {
                    case "SALLE" -> "salles";
                    case "COURS" -> "cours";
                    case "USER"  -> "utilisateurs";
                    default      -> "cours";
                };
                javafx.application.Platform.runLater(() -> navigationHandler.accept(action));
            }
            return;
        }
        close();
    }

    private static class ResultItem {
        final String icon, cat, label, sub, type;
        ResultItem(String icon, String cat, String label, String sub, String type) {
            this.icon = icon; this.cat = cat; this.label = label; this.sub = sub; this.type = type;
        }
    }
}
