package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.*;

public class AdminUsersPage extends Stage {

    private final TableView<Utilisateur> table = new TableView<>();
    private final ObservableList<Utilisateur> usersList = FXCollections.observableArrayList();

    public AdminUsersPage() {
        setTitle("Gestion des utilisateurs - Administrateur");
        setWidth(1000);
        setHeight(700);
        centerOnScreen();

        VBox root = new VBox(20);
        root.setPadding(new Insets(30));
        root.setStyle("-fx-background-color: #0d1526;");

        Label title = new Label("👥 Gestion des utilisateurs");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #e2e8f0;");

        Label subtitle = new Label("Ajoutez, consultez et supprimez les comptes utilisateurs de la plateforme.");
        subtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748b;");

        Button btnAdd = new Button("➕ Ajouter un utilisateur");
        btnAdd.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 9 18; -fx-background-radius: 9; -fx-cursor: hand;");
        btnAdd.setOnAction(e -> showAddUserDialog());

        Button btnRefresh = new Button("🔄 Actualiser");
        btnRefresh.setStyle(Theme.btnPrimary());
        btnRefresh.setOnAction(e -> loadUsers());

        HBox buttonsBox = new HBox(12, btnAdd, btnRefresh);
        buttonsBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        TableColumn<Utilisateur, String> colNom = new TableColumn<>("Nom");
        colNom.setCellValueFactory(new PropertyValueFactory<>("nom"));
        colNom.setPrefWidth(120);

        TableColumn<Utilisateur, String> colPrenom = new TableColumn<>("Prénom");
        colPrenom.setCellValueFactory(new PropertyValueFactory<>("prenom"));
        colPrenom.setPrefWidth(120);

        TableColumn<Utilisateur, String> colEmail = new TableColumn<>("Email");
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colEmail.setPrefWidth(260);

        TableColumn<Utilisateur, String> colRole = new TableColumn<>("Rôle");
        colRole.setCellValueFactory(new PropertyValueFactory<>("role"));
        colRole.setPrefWidth(130);
        colRole.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String role, boolean empty) {
                super.updateItem(role, empty);
                if (empty || role == null) { setText(null); setStyle(""); return; }
                setText(role);
                String color = switch (role) {
                    case "ADMIN"        -> "#ef4444";
                    case "GESTIONNAIRE" -> "#f59e0b";
                    case "ENSEIGNANT"   -> "#3b82f6";
                    default             -> "#10b981";
                };
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });

        TableColumn<Utilisateur, Void> colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(200);
        colActions.setCellFactory(param -> new TableCell<>() {
            private final Button btnDelete = new Button("Supprimer");

            {
                btnDelete.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white;");
                btnDelete.setOnAction(event -> {
                    Utilisateur user = getTableRow().getItem();
                    if (user != null) deleteUser(user);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btnDelete);
            }
        });

        table.getColumns().addAll(colNom, colPrenom, colEmail, colRole, colActions);
        table.setStyle("-fx-background-color: #1e293b; -fx-border-color: #334155; -fx-border-radius: 10; -fx-background-radius: 10;");
        table.setItems(usersList);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("Aucun utilisateur trouvé") {{ setStyle("-fx-text-fill: #64748b;"); }});

        root.getChildren().addAll(title, subtitle, buttonsBox, table);

        setScene(new Scene(root));
        loadUsers();
        show();
    }

    private void loadUsers() {
        usersList.clear();
        String sql = "SELECT id, email, role, nom, prenom FROM utilisateurs ORDER BY nom, prenom";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                Utilisateur u = new Utilisateur();
                u.setId(rs.getInt("id"));
                u.setEmail(rs.getString("email"));
                u.setRole(rs.getString("role"));
                u.setNom(rs.getString("nom"));
                u.setPrenom(rs.getString("prenom"));
                usersList.add(u);
            }
        } catch (SQLException e) {
            showAlert(Alert.AlertType.ERROR, "Erreur", "Impossible de charger les utilisateurs : " + e.getMessage());
        }
    }

    private void showAddUserDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Ajouter un utilisateur");

        VBox vbox = new VBox(10);
        vbox.setPadding(new Insets(24));
        vbox.setStyle("-fx-background-color: #f8fafc;");

        Label titleLbl = new Label("Nouvel utilisateur");
        titleLbl.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill:" + Theme.TEXT + ";");

        TextField prenomField = new TextField();
        prenomField.setPromptText("Prénom");
        prenomField.setStyle("-fx-padding: 8; -fx-background-radius: 6;");

        TextField nomField = new TextField();
        nomField.setPromptText("Nom");
        nomField.setStyle("-fx-padding: 8; -fx-background-radius: 6;");

        TextField emailField = new TextField();
        emailField.setPromptText("Email");
        emailField.setStyle("-fx-padding: 8; -fx-background-radius: 6;");

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Mot de passe");
        passwordField.setStyle("-fx-padding: 8; -fx-background-radius: 6;");

        ComboBox<String> roleCombo = new ComboBox<>();
        roleCombo.getItems().addAll("ADMIN", "GESTIONNAIRE", "ENSEIGNANT", "ETUDIANT");
        roleCombo.setValue("ETUDIANT");
        roleCombo.setMaxWidth(Double.MAX_VALUE);

        Button btnSave = new Button("✅ Enregistrer");
        btnSave.setStyle("-fx-background-color: #10b981; -fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 9 20; -fx-background-radius: 8; -fx-cursor: hand;");
        btnSave.setMaxWidth(Double.MAX_VALUE);

        btnSave.setOnAction(e -> {
            String prenom = prenomField.getText().trim();
            String nom    = nomField.getText().trim();
            String email  = emailField.getText().trim();
            String password = passwordField.getText();
            String role   = roleCombo.getValue();

            if (prenom.isEmpty() || nom.isEmpty() || email.isEmpty() || password.isEmpty() || role == null) {
                showAlert(Alert.AlertType.WARNING, "Champs requis", "Veuillez remplir tous les champs obligatoires.");
                return;
            }

            addUser(prenom, nom, email, password, role);
            dialog.close();
        });

        vbox.getChildren().addAll(
                titleLbl,
                new Label("Prénom :"), prenomField,
                new Label("Nom :"),    nomField,
                new Label("Email :"),  emailField,
                new Label("Mot de passe :"), passwordField,
                new Label("Rôle :"),   roleCombo,
                btnSave
        );

        dialog.setScene(new Scene(vbox, 420, 460));
        dialog.showAndWait();
    }

    private void addUser(String prenom, String nom, String email, String password, String role) {
        String sql = "INSERT INTO utilisateurs (prenom, nom, email, mot_de_passe, role) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, prenom);
            ps.setString(2, nom);
            ps.setString(3, email);
            ps.setString(4, password); // À hasher en production !
            ps.setString(5, role);
            ps.executeUpdate();
            showAlert(Alert.AlertType.INFORMATION, "Succès", "Utilisateur " + prenom + " " + nom + " ajouté avec succès.");
            loadUsers();
        } catch (SQLException e) {
            showAlert(Alert.AlertType.ERROR, "Erreur", "Échec ajout : " + e.getMessage());
        }
    }

    private void deleteUser(Utilisateur user) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmation");
        confirm.setHeaderText("Supprimer " + user.getEmail() + " ?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            String sql = "DELETE FROM utilisateurs WHERE email = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, user.getEmail());
                ps.executeUpdate();
                showAlert(Alert.AlertType.INFORMATION, "Succès", "Utilisateur supprimé.");
                loadUsers();
            } catch (SQLException e) {
                showAlert(Alert.AlertType.ERROR, "Erreur", "Échec suppression : " + e.getMessage());
            }
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}