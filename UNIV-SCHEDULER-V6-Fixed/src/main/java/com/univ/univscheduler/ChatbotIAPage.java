package com.univ.univscheduler;

import com.univ.univscheduler.ia.IASchedulerEngine;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Page Chatbot IA — Assistant intelligent UNIV-AI
 */
public class ChatbotIAPage {

    private VBox messagesBox;
    private ScrollPane scrollMessages;
    private TextField inputField;

    public Pane build() {
        VBox root = new VBox(0);
        root.setStyle("-fx-background-color:" + Theme.BG + ";");
        root.setPadding(new Insets(28, 34, 0, 34));

        // Header
        HBox header = new HBox(14);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 20, 0));

        VBox avatarBox = new VBox(0);
        Label avatar = new Label("🤖");
        avatar.setStyle(
            "-fx-font-size:28px; -fx-background-color:linear-gradient(to bottom right," + Theme.ACCENT + "," + Theme.ACCENT4 + "); " +
            "-fx-background-radius:14; -fx-padding:8 10; -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.5),12,0,0,2);"
        );
        avatarBox.getChildren().add(avatar);

        VBox titleBox = new VBox(3);
        HBox.setHgrow(titleBox, Priority.ALWAYS);
        Label t = new Label("UNIV-AI — Assistant Intelligent");
        t.setStyle(Theme.title(20));
        Label s = new Label("Posez vos questions sur les salles, emplois du temps, conflits...");
        s.setStyle(Theme.subtitle());

        HBox statusRow = new HBox(8);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        Label statusDot = new Label("●");
        statusDot.setStyle("-fx-font-size:8px; -fx-text-fill:" + Theme.GREEN + ";");
        Label statusText = new Label("IA active • Modèle UNIV-SCHEDULER v2.0");
        statusText.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.GREEN + "; -fx-font-weight:600;");
        statusRow.getChildren().addAll(statusDot, statusText);
        titleBox.getChildren().addAll(t, s, statusRow);

        // Stats IA
        HBox statsRow = new HBox(10);
        statsRow.setAlignment(Pos.CENTER_RIGHT);
        statsRow.getChildren().addAll(
            iaStatBadge("🏛️ 14", "Salles libres"),
            iaStatBadge("⚠️ 3", "Conflits"),
            iaStatBadge("📚 28", "Cours/jour")
        );

        header.getChildren().addAll(avatarBox, titleBox, statsRow);

        // Zone de messages
        messagesBox = new VBox(12);
        messagesBox.setPadding(new Insets(10, 4, 10, 4));

        scrollMessages = new ScrollPane(messagesBox);
        scrollMessages.setStyle(Theme.scrollPane());
        scrollMessages.setFitToWidth(true);
        VBox.setVgrow(scrollMessages, Priority.ALWAYS);

        // Suggestions rapides
        HBox suggestions = new HBox(8);
        suggestions.setPadding(new Insets(12, 0, 10, 0));
        suggestions.setAlignment(Pos.CENTER_LEFT);
        Label sugLbl = new Label("Suggestions :");
        sugLbl.setStyle("-fx-font-size:11px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-weight:600;");
        suggestions.getChildren().add(sugLbl);
        String[] quickQ = {"Salles disponibles", "Conflits actifs", "Mon emploi du temps", "Statistiques", "Comment réserver ?"};
        for (String q : quickQ) {
            Button b = new Button(q);
            b.setStyle(
                "-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT2 + "; " +
                "-fx-font-size:11px; -fx-font-weight:600; -fx-padding:5 12; -fx-background-radius:16; " +
                "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:16; -fx-border-width:1; -fx-cursor:hand;"
            );
            b.setOnMouseEntered(e -> b.setStyle("-fx-background-color:rgba(61,126,255,0.15); -fx-text-fill:" + Theme.ACCENT + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:5 12; -fx-background-radius:16; -fx-border-color:rgba(61,126,255,0.4); -fx-border-radius:16; -fx-border-width:1; -fx-cursor:hand;"));
            b.setOnMouseExited(e -> b.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-text-fill:" + Theme.TEXT2 + "; -fx-font-size:11px; -fx-font-weight:600; -fx-padding:5 12; -fx-background-radius:16; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:16; -fx-border-width:1; -fx-cursor:hand;"));
            b.setOnAction(e -> { inputField.setText(q); sendMessage(); });
            suggestions.getChildren().add(b);
        }

        // Zone de saisie
        HBox inputRow = new HBox(10);
        inputRow.setPadding(new Insets(10, 0, 24, 0));
        inputRow.setAlignment(Pos.CENTER);

        inputField = new TextField();
        inputField.setPromptText("Posez votre question à UNIV-AI...");
        Theme.applyFieldFocus(inputField);
        inputField.setStyle(Theme.field() + " -fx-font-size:13px; -fx-padding:12 16;");
        HBox.setHgrow(inputField, Priority.ALWAYS);
        inputField.setOnAction(e -> sendMessage());

        Button sendBtn = new Button("Envoyer ↗");
        sendBtn.setStyle(Theme.btnPrimary() + " -fx-font-size:13px; -fx-padding:12 20;");
        sendBtn.setOnMouseEntered(e -> sendBtn.setStyle(Theme.btnPrimaryHover() + " -fx-font-size:13px; -fx-padding:12 20;"));
        sendBtn.setOnMouseExited(e -> sendBtn.setStyle(Theme.btnPrimary() + " -fx-font-size:13px; -fx-padding:12 20;"));
        sendBtn.setOnAction(e -> sendMessage());

        Button clearBtn = new Button("🗑️");
        clearBtn.setStyle(Theme.btnGhost() + " -fx-font-size:14px; -fx-padding:11 14;");
        clearBtn.setOnAction(e -> { messagesBox.getChildren().clear(); ajouterMessageBot("🤖 Conversation effacée. Je suis prêt pour vos nouvelles questions !"); });

        inputRow.getChildren().addAll(inputField, sendBtn, clearBtn);

        root.getChildren().addAll(header, scrollMessages, suggestions, inputRow);

        // Message de bienvenue
        ajouterMessageBot("👋 Bonjour ! Je suis **UNIV-AI**, l'assistant intelligent de UNIV-SCHEDULER.\n\n" +
            "Je peux vous aider à :\n" +
            "🔍 Trouver une salle disponible\n" +
            "⚠️ Analyser et résoudre les conflits\n" +
            "📅 Consulter les emplois du temps\n" +
            "📊 Générer des statistiques d'occupation\n" +
            "💡 Suggérer les meilleures salles pour vos cours\n\n" +
            "Que puis-je faire pour vous aujourd'hui ?");

        return root;
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        inputField.clear();

        // Message utilisateur
        ajouterMessageUser(text);

        // Indicateur de frappe
        HBox typing = ajouterTypingIndicator();

        // Réponse après délai simulé
        new Thread(() -> {
            try { Thread.sleep(800 + (long)(Math.random() * 600)); } catch (InterruptedException ignored) {}
            String reponse = IASchedulerEngine.repondreQuestion(text);
            Platform.runLater(() -> {
                messagesBox.getChildren().remove(typing);
                ajouterMessageBot(reponse);
            });
        }).start();
    }

    private void ajouterMessageUser(String text) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_RIGHT);

        VBox bubble = new VBox(4);
        bubble.setMaxWidth(520);
        bubble.setPadding(new Insets(11, 16, 11, 16));
        bubble.setStyle(
            "-fx-background-color:" + Theme.ACCENT + "; -fx-background-radius:18 18 4 18; " +
            "-fx-effect:dropshadow(gaussian,rgba(61,126,255,0.35),8,0,0,2);"
        );
        Label txt = new Label(text);
        txt.setWrapText(true);
        txt.setStyle("-fx-font-size:13px; -fx-text-fill:white; -fx-font-weight:500;");
        Label time = new Label(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        time.setStyle("-fx-font-size:10px; -fx-text-fill:rgba(255,255,255,0.7);");
        bubble.getChildren().addAll(txt, time);
        row.getChildren().add(bubble);

        bubble.setOpacity(0);
        bubble.setTranslateX(20);
        messagesBox.getChildren().add(row);
        FadeTransition ft = new FadeTransition(Duration.millis(200), bubble); ft.setToValue(1);
        TranslateTransition tt = new TranslateTransition(Duration.millis(200), bubble); tt.setToX(0);
        new ParallelTransition(ft, tt).play();
        scrollToBottom();
    }

    private void ajouterMessageBot(String text) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.TOP_LEFT);

        Label av = new Label("🤖");
        av.setStyle("-fx-font-size:16px; -fx-background-color:linear-gradient(to bottom right," + Theme.ACCENT + "," + Theme.ACCENT4 + "); -fx-background-radius:10; -fx-padding:5 7; -fx-min-width:34; -fx-min-height:34; -fx-alignment:center;");

        VBox bubble = new VBox(6);
        bubble.setMaxWidth(580);
        bubble.setPadding(new Insets(13, 16, 11, 16));
        bubble.setStyle(
            "-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:4 18 18 18; " +
            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:4 18 18 18; -fx-border-width:1; " +
            "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.2),6,0,0,2);"
        );

        // Formater le texte (gras avec **)
        String[] lines = text.split("\n");
        for (String line : lines) {
            if (line.isEmpty()) { bubble.getChildren().add(new Region() {{ setMinHeight(4); }}); continue; }
            Label l = new Label(line.replace("**", ""));
            l.setWrapText(true);
            if (line.contains("**")) l.setStyle("-fx-font-size:12.5px; -fx-text-fill:" + Theme.TEXT + "; -fx-font-weight:700;");
            else l.setStyle("-fx-font-size:12.5px; -fx-text-fill:" + Theme.TEXT2 + ";");
            bubble.getChildren().add(l);
        }

        Label time = new Label(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + " • UNIV-AI");
        time.setStyle("-fx-font-size:10px; -fx-text-fill:" + Theme.TEXT3 + ";");
        bubble.getChildren().add(time);

        row.getChildren().addAll(av, bubble);
        bubble.setOpacity(0);
        bubble.setTranslateX(-20);
        messagesBox.getChildren().add(row);
        FadeTransition ft = new FadeTransition(Duration.millis(250), bubble); ft.setToValue(1);
        TranslateTransition tt = new TranslateTransition(Duration.millis(250), bubble); tt.setToX(0);
        new ParallelTransition(ft, tt).play();
        scrollToBottom();
    }

    private HBox ajouterTypingIndicator() {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        Label av = new Label("🤖");
        av.setStyle("-fx-font-size:16px; -fx-background-color:" + Theme.SURFACE3 + "; -fx-background-radius:10; -fx-padding:5 7;");
        Label typing = new Label("UNIV-AI rédige une réponse...");
        typing.setStyle("-fx-font-size:12px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-style:italic; " +
            "-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:18; -fx-padding:10 16; " +
            "-fx-border-color:" + Theme.BORDER + "; -fx-border-radius:18; -fx-border-width:1;");
        FadeTransition ft = new FadeTransition(Duration.millis(600), typing); ft.setFromValue(0.4); ft.setToValue(1); ft.setCycleCount(Timeline.INDEFINITE); ft.setAutoReverse(true); ft.play();
        row.getChildren().addAll(av, typing);
        messagesBox.getChildren().add(row);
        scrollToBottom();
        return row;
    }

    private void scrollToBottom() {
        Platform.runLater(() -> scrollMessages.setVvalue(1.0));
    }

    private HBox iaStatBadge(String value, String label) {
        VBox box = new VBox(2); box.setAlignment(Pos.CENTER); box.setPadding(new Insets(8 ,12,8,12));
        box.setStyle("-fx-background-color:" + Theme.SURFACE2 + "; -fx-background-radius:10; -fx-border-color:" + Theme.BORDER + "; -fx-border-radius:10; -fx-border-width:1;");
        box.getChildren().addAll(
            new Label(value) {{ setStyle("-fx-font-size:13px; -fx-font-weight:900; -fx-text-fill:" + Theme.TEXT + ";"); }},
            new Label(label) {{ setStyle("-fx-font-size:9px; -fx-text-fill:" + Theme.TEXT3 + "; -fx-font-weight:600;"); }}
        );
        HBox h = new HBox(box); return h;
    }
}
