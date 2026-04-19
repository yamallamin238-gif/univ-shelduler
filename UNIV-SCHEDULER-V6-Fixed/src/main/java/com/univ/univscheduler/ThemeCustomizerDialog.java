package com.univ.univscheduler;

import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

/**
 * ══════════════════════════════════════════════════════════════
 *  UNIV-SCHEDULER — Personnalisation du thème
 *  Permet de choisir parmi 6 couleurs d'accent prédéfinies
 * ══════════════════════════════════════════════════════════════
 */
public class ThemeCustomizerDialog {

    private static final String[][] PALETTES = {
        {"Bleu UIDT",    "#3d7eff", "rgba(61,126,255,0.15)",  "Thème par défaut"},
        {"Violet",       "#c084fc", "rgba(192,132,252,0.15)", "Élégant et moderne"},
        {"Émeraude",     "#00e5c3", "rgba(0,229,195,0.15)",   "Frais et dynamique"},
        {"Orange",       "#ff6b35", "rgba(255,107,53,0.15)",  "Énergique et chaleureux"},
        {"Rose",         "#f472b6", "rgba(244,114,182,0.15)", "Créatif et distinctif"},
        {"Or",           "#ffd32a", "rgba(255,211,42,0.15)",  "Luxueux et prestigieux"},
    };

    public static void show(Runnable onThemeChanged) {
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("🎨 Personnaliser le thème");
        dlg.getDialogPane().setStyle("-fx-background-color:" + Theme.SURFACE + ";");

        VBox content = new VBox(18);
        content.setPadding(new Insets(20));

        Label title = new Label("Choisissez votre couleur d'accent");
        title.setStyle("-fx-font-size:15px; -fx-font-weight:800; -fx-text-fill:" + Theme.TEXT + ";");

        Label sub = new Label("Le changement s'applique immédiatement");
        sub.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + ";");

        GridPane grid = new GridPane();
        grid.setHgap(12); grid.setVgap(12);

        for (int i = 0; i < PALETTES.length; i++) {
            String[] p = PALETTES[i];
            String accent = p[1];
            VBox card = new VBox(8);
            card.setAlignment(Pos.CENTER);
            card.setPadding(new Insets(14, 16, 14, 16));
            card.setCursor(javafx.scene.Cursor.HAND);

            boolean isCurrent = Theme.ACCENT.equals(accent);
            card.setStyle(
                "-fx-background-color:" + (isCurrent ? p[2] : Theme.SURFACE2) + ";" +
                "-fx-background-radius:12;" +
                "-fx-border-color:" + (isCurrent ? accent : Theme.BORDER) + ";" +
                "-fx-border-radius:12; -fx-border-width:" + (isCurrent ? "2" : "1") + ";"
            );

            // Color swatch
            Label swatch = new Label("  ");
            swatch.setStyle(
                "-fx-background-color:" + accent + ";" +
                "-fx-background-radius:50; -fx-min-width:36; -fx-min-height:36;" +
                "-fx-max-width:36; -fx-max-height:36;" +
                "-fx-effect:dropshadow(gaussian," + accent + ",12,0.5,0,0);"
            );

            Label name = new Label(p[0]);
            name.setStyle("-fx-font-size:12px; -fx-font-weight:700; -fx-text-fill:" + Theme.TEXT + ";");

            Label desc = new Label(p[3]);
            desc.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
            desc.setWrapText(true);

            if (isCurrent) {
                Label current = new Label("✓ Actuel");
                current.setStyle("-fx-font-size:9px; -fx-font-weight:700; -fx-text-fill:" + accent + ";");
                card.getChildren().addAll(swatch, name, desc, current);
            } else {
                card.getChildren().addAll(swatch, name, desc);
            }

            card.setOnMouseEntered(e -> card.setStyle(
                "-fx-background-color:" + p[2] + "; -fx-background-radius:12;" +
                "-fx-border-color:" + accent + "; -fx-border-radius:12; -fx-border-width:2;" +
                "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.3),12,0,0,4);"
            ));
            card.setOnMouseExited(e -> card.setStyle(
                "-fx-background-color:" + (isCurrent ? p[2] : Theme.SURFACE2) + "; -fx-background-radius:12;" +
                "-fx-border-color:" + (isCurrent ? accent : Theme.BORDER) + "; -fx-border-radius:12; -fx-border-width:" + (isCurrent ? "2" : "1") + ";"
            ));
            card.setOnMouseClicked(e -> {
                ThemeManager.getInstance().setAccent(accent);
                dlg.close();
                if (onThemeChanged != null) onThemeChanged.run();
            });

            grid.add(card, i % 3, i / 3);
        }

        // Sélecteur de mode clair/sombre
        HBox modeRow = new HBox(14);
        modeRow.setAlignment(Pos.CENTER_LEFT);
        modeRow.setPadding(new Insets(12, 0, 0, 0));

        Label modeLabel = new Label("Mode d'affichage :");
        modeLabel.setStyle("-fx-font-size:13px; -fx-text-fill:" + Theme.TEXT + ";");

        Button btnDark = new Button("🌙  Mode sombre");
        Button btnLight = new Button("☀️  Mode clair");
        String btnActive = Theme.btnPrimary() + " -fx-font-size:12px; -fx-padding:8 16;";
        String btnInactive = Theme.btnGhost() + " -fx-font-size:12px; -fx-padding:8 16;";

        if (ThemeManager.getInstance().isDark()) {
            btnDark.setStyle(btnActive);
            btnLight.setStyle(btnInactive);
        } else {
            btnDark.setStyle(btnInactive);
            btnLight.setStyle(btnActive);
        }

        btnDark.setOnAction(e -> {
            if (!ThemeManager.getInstance().isDark()) {
                ThemeManager.getInstance().toggle();
                dlg.close();
                if (onThemeChanged != null) onThemeChanged.run();
            }
        });
        btnLight.setOnAction(e -> {
            if (ThemeManager.getInstance().isDark()) {
                ThemeManager.getInstance().toggle();
                dlg.close();
                if (onThemeChanged != null) onThemeChanged.run();
            }
        });
        modeRow.getChildren().addAll(modeLabel, btnDark, btnLight);

        content.getChildren().addAll(title, sub, grid, modeRow);
        dlg.getDialogPane().setContent(content);
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dlg.showAndWait();
    }
}
