package com.univ.univscheduler;

import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

/**
 * UNIV-SCHEDULER — NotificationBell
 *
 * Widget cloche 🔔 pour la topbar :
 *  - Badge rouge avec le nombre de non-lus
 *  - Polling automatique toutes les 20s
 *  - Animation de rebond à chaque nouveau message
 *  - Popup au survol montrant les 3 dernières notifications
 *  - Clic pour naviguer vers la page Notifications (callback)
 */
public class NotificationBell {

    private final int userId;
    private Runnable onClickNavigate;   // callback pour navigation
    private Label badge;
    private StackPane bell;

    public NotificationBell(int userId) {
        this.userId = userId;
    }

    /** Optionnel : action à exécuter au clic sur la cloche */
    public NotificationBell onNavigate(Runnable r) {
        this.onClickNavigate = r;
        return this;
    }

    public HBox build() {
        // ── Icône cloche ──
        Label icon = new Label("🔔");
        icon.setStyle("-fx-font-size:17px;");

        // ── Badge compteur ──
        badge = new Label("");
        badge.setVisible(false);
        badge.setStyle(
            "-fx-background-color:" + Theme.RED + "; -fx-text-fill:white; " +
            "-fx-font-size:8px; -fx-font-weight:700; " +
            "-fx-min-width:15; -fx-min-height:15; -fx-max-width:19; -fx-max-height:15; " +
            "-fx-background-radius:8; -fx-alignment:CENTER;"
        );
        StackPane.setAlignment(badge, Pos.TOP_RIGHT);
        StackPane.setMargin(badge, new Insets(-4, -4, 0, 0));

        bell = new StackPane(icon, badge);
        bell.setAlignment(Pos.CENTER);
        bell.setMinSize(38, 38);
        bell.setMaxSize(38, 38);

        String styleNormal = "-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:10; " +
            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:10; -fx-border-width:1; -fx-cursor:hand;";
        String styleHover = "-fx-background-color:rgba(61,126,255,0.15); -fx-background-radius:10; " +
            "-fx-border-color:" + Theme.ACCENT + "; -fx-border-radius:10; -fx-border-width:1; -fx-cursor:hand;";

        bell.setStyle(styleNormal);
        bell.setOnMouseEntered(e -> bell.setStyle(styleHover));
        bell.setOnMouseExited(e -> bell.setStyle(styleNormal));
        bell.setOnMouseClicked(e -> { if (onClickNavigate != null) onClickNavigate.run(); });

        // Tooltip dynamique
        Tooltip tt = new Tooltip("Notifications");
        tt.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT + "; -fx-font-size:12px; -fx-background-radius:8; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:8;");
        Tooltip.install(bell, tt);

        // Enregistrement du listener
        NotificationService.addListener(count -> updateBadge(count, tt));

        // Charger le count immédiatement en arrière-plan
        NotificationService.forceRefresh(userId);

        HBox wrapper = new HBox(bell);
        wrapper.setAlignment(Pos.CENTER);
        return wrapper;
    }

    private void updateBadge(int count, Tooltip tt) {
        if (badge == null) return;
        if (count > 0) {
            String prev = badge.getText();
            badge.setText(count > 99 ? "99+" : String.valueOf(count));
            badge.setVisible(true);
            tt.setText("🔔 " + count + " notification" + (count > 1 ? "s" : "") + " non lue" + (count > 1 ? "s" : ""));

            // Animation rebond si le nombre a changé
            if (!badge.getText().equals(prev)) bounce(badge);
        } else {
            badge.setVisible(false);
            tt.setText("🔔 Aucune nouvelle notification");
        }
    }

    private void bounce(javafx.scene.Node node) {
        ScaleTransition st = new ScaleTransition(Duration.millis(120), node);
        st.setFromX(0.5); st.setToX(1.15);
        st.setFromY(0.5); st.setToY(1.15);
        st.setOnFinished(ev -> {
            ScaleTransition back = new ScaleTransition(Duration.millis(80), node);
            back.setToX(1.0); back.setToY(1.0);
            back.play();
        });
        st.play();
    }
}
