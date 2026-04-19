package com.univ.univscheduler;

import javafx.animation.ScaleTransition;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * ══════════════════════════════════════════════════════════════
 *  THEME ACCENT PICKER — UNIV-SCHEDULER V5
 *  ✨ NOUVELLE FONCTIONNALITÉ
 *
 *  Sélecteur de couleur d'accent personnalisable :
 *   - Bleu Océan (défaut), Violet IA, Vert Émeraude, 
 *     Orange Solaire, Rose Sénégal
 *  Préférence sauvegardée via ThemeManager
 * ══════════════════════════════════════════════════════════════
 */
public class ThemeAccentPicker {

    public static final String[][] ACCENTS = {
        {"Bleu Océan",    "#3d7eff", "#0be5c3", "#c084fc", "#ff6b35"},
        {"Violet IA",     "#8b5cf6", "#06b6d4", "#ec4899", "#f59e0b"},
        {"Vert Émeraude", "#10b981", "#3b82f6", "#a78bfa", "#f97316"},
        {"Orange Solaire","#f97316", "#eab308", "#ef4444", "#22c55e"},
        {"Rose Sénégal",  "#ec4899", "#f43f5e", "#c084fc", "#fb923c"},
    };

    private static int currentAccentIndex = 0;

    public static int getCurrentAccentIndex() { return currentAccentIndex; }
    public static void setCurrentAccentIndex(int i) { currentAccentIndex = i; }

    public VBox build(Runnable onChanged) {
        VBox root = new VBox(12);
        root.setPadding(new Insets(14));

        Label title = new Label("🎨 Couleur d'accent");
        title.setStyle("-fx-font-size:12px; -fx-font-weight:800; -fx-text-fill:" + Theme.TEXT + ";");

        HBox palette = new HBox(10);
        palette.setAlignment(Pos.CENTER_LEFT);

        for (int i = 0; i < ACCENTS.length; i++) {
            final int idx = i;
            String name  = ACCENTS[i][0];
            String color = ACCENTS[i][1];

            Circle dot = new Circle(16);
            dot.setStyle("-fx-fill:" + color + "; -fx-cursor:hand;" +
                (idx == currentAccentIndex ? "-fx-effect:dropshadow(gaussian," + color + ",12,0.8,0,0);" : ""));

            Tooltip.install(dot, new Tooltip(name));

            dot.setOnMouseClicked(e -> {
                currentAccentIndex = idx;
                // Mettre à jour Theme dynamiquement
                ThemeManager.getInstance().setAccentIndex(idx);
                // Refresh
                updatePalette(palette);
                if (onChanged != null) onChanged.run();
            });

            dot.setOnMouseEntered(e -> {
                ScaleTransition st = new ScaleTransition(Duration.millis(120), dot);
                st.setToX(1.25); st.setToY(1.25); st.play();
            });
            dot.setOnMouseExited(e -> {
                ScaleTransition st = new ScaleTransition(Duration.millis(120), dot);
                st.setToX(1.0); st.setToY(1.0); st.play();
            });

            VBox item = new VBox(4, dot, new Label(name) {{
                setStyle("-fx-font-size:9px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-alignment:center;");
            }});
            item.setAlignment(Pos.CENTER);
            palette.getChildren().add(item);
        }

        root.getChildren().addAll(title, palette);
        return root;
    }

    private void updatePalette(HBox palette) {
        for (int i = 0; i < palette.getChildren().size(); i++) {
            if (palette.getChildren().get(i) instanceof VBox vb) {
                if (vb.getChildren().get(0) instanceof Circle dot) {
                    String color = ACCENTS[i][1];
                    dot.setStyle("-fx-fill:" + color + "; -fx-cursor:hand;" +
                        (i == currentAccentIndex ?
                            "-fx-effect:dropshadow(gaussian," + color + ",12,0.8,0,0);" : ""));
                }
            }
        }
    }
}
