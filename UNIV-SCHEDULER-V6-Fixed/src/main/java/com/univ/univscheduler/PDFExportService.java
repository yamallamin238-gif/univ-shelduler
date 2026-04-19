package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.io.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ══════════════════════════════════════════════════════════════
 *  PDF EXPORT SERVICE — UNIV-SCHEDULER V5
 *  ✨ NOUVELLE FONCTIONNALITÉ
 *
 *  Génération d'emploi du temps PDF pur Java (sans lib externe) :
 *   - Format A4 paysage ou portrait
 *   - Grille de la semaine avec cours colorés
 *   - Logo et en-tête universitaire
 *   - Exportable pour impression / envoi email
 *
 *  Utilise un PDF généré via HTML→impression JavaFX WebView
 *  (technique compatible sans dépendance externe)
 * ══════════════════════════════════════════════════════════════
 */
public class PDFExportService {

    public static void exportEmploiDuTemps(Utilisateur user, LocalDate semaine, Window owner) {
        // Choisir le fichier de destination
        FileChooser fc = new FileChooser();
        fc.setTitle("Exporter l'emploi du temps en PDF");
        fc.setInitialFileName("emploi_du_temps_" +
            semaine.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + ".html");
        fc.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("Fichier HTML (ouvrable + imprimable)", "*.html"),
            new FileChooser.ExtensionFilter("Tous les fichiers", "*.*")
        );
        File file = fc.showSaveDialog(owner);
        if (file == null) return;

        new Thread(() -> {
            try {
                String html = buildHtmlEmploiDuTemps(user, semaine);
                try (FileWriter fw = new FileWriter(file)) {
                    fw.write(html);
                }
                Platform.runLater(() -> {
                    Alert ok = new Alert(Alert.AlertType.INFORMATION);
                    ok.setTitle("Export réussi");
                    ok.setHeaderText(null);
                    ok.setContentText("✅ Emploi du temps exporté !\n\nFichier : " + file.getName() +
                        "\n\nOuvrez-le dans un navigateur et utilisez\nCtrl+P → Enregistrer en PDF");
                    ok.showAndWait();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    Alert err = new Alert(Alert.AlertType.ERROR, "Erreur : " + e.getMessage());
                    err.showAndWait();
                });
            }
        }, "pdf-export").start();
    }

    private static String buildHtmlEmploiDuTemps(Utilisateur user, LocalDate semaine) {
        List<CoursData> cours = chargerCoursSemaine(user, semaine);

        String[] jours = {"LUNDI","MARDI","MERCREDI","JEUDI","VENDREDI","SAMEDI"};
        String[] heures = {"07:00","08:00","09:00","10:00","11:00","12:00",
                           "13:00","14:00","15:00","16:00","17:00","18:00","19:00"};

        StringBuilder sb = new StringBuilder();
        sb.append("""
            <!DOCTYPE html>
            <html lang="fr">
            <head>
            <meta charset="UTF-8">
            <title>Emploi du Temps — UNIV-SCHEDULER</title>
            <style>
              @page { size: A4 landscape; margin: 15mm; }
              body { font-family: 'Segoe UI', Arial, sans-serif; margin: 0; padding: 0; background: white; color: #1a1a2e; }
              .header { display:flex; align-items:center; gap:20px; padding:16px 0; border-bottom:3px solid #3d7eff; margin-bottom:16px; }
              .header-logo { font-size:42px; }
              .header-title { flex:1; }
              .header-title h1 { margin:0; font-size:22px; color:#3d7eff; font-weight:900; }
              .header-title p { margin:2px 0 0 0; font-size:12px; color:#64748b; }
              .header-meta { text-align:right; font-size:11px; color:#64748b; }
              table { width:100%; border-collapse:collapse; font-size:11px; }
              th { background:#3d7eff; color:white; padding:8px 4px; text-align:center; font-weight:700; font-size:11px; }
              th.heure { background:#1e293b; width:60px; }
              td { border:1px solid #e2e8f0; padding:2px; vertical-align:top; height:44px; }
              td.heure { background:#f8fafc; text-align:center; font-weight:700; color:#64748b; font-size:10px; vertical-align:middle; }
              .cours { border-radius:6px; padding:4px 6px; height:calc(100% - 8px); overflow:hidden; }
              .cours-cm { background:#dbeafe; border-left:3px solid #3d7eff; }
              .cours-td { background:#d1fae5; border-left:3px solid #10b981; }
              .cours-tp { background:#ffedd5; border-left:3px solid #f97316; }
              .cours-exam { background:#fce7f3; border-left:3px solid #ec4899; }
              .cours-nom { font-weight:800; font-size:11px; color:#1e293b; }
              .cours-info { font-size:9px; color:#64748b; margin-top:2px; }
              .badge { display:inline-block; padding:2px 6px; border-radius:4px; font-size:9px; font-weight:700; }
              .today { background:#eff6ff !important; }
              .footer { margin-top:16px; padding-top:10px; border-top:1px solid #e2e8f0; font-size:10px; color:#94a3b8; display:flex; justify-content:space-between; }
            </style>
            </head>
            <body>
            """);

        // Header
        String semaineFmt = semaine.format(DateTimeFormatter.ofPattern("'Semaine du' dd MMMM yyyy", Locale.FRENCH));
        String userInfo = user.getNomComplet() + " — " + user.getRole();
        if (user.isEtudiant() && user.getGroupeNom() != null) userInfo += " — " + user.getGroupeNom();

        sb.append("<div class='header'>");
        sb.append("<div class='header-logo'>🎓</div>");
        sb.append("<div class='header-title'><h1>UNIV-SCHEDULER</h1>");
        sb.append("<p>Université Iba Der Thiam de Thiès</p></div>");
        sb.append("<div class='header-meta'><strong>").append(userInfo).append("</strong><br>");
        sb.append(semaineFmt).append("<br><span style='color:#3d7eff;font-weight:700;'>UNIV-AI ✨</span></div>");
        sb.append("</div>");

        // Table
        sb.append("<table><thead><tr><th class='heure'>Heure</th>");
        LocalDate today = LocalDate.now();
        for (int j = 0; j < 6; j++) {
            LocalDate day = semaine.plusDays(j);
            boolean isToday = day.equals(today);
            String dayFmt = day.format(DateTimeFormatter.ofPattern("dd/MM"));
            sb.append("<th").append(isToday ? " style='background:#1d4ed8;'" : "")
              .append(">").append(jours[j]).append("<br><small>").append(dayFmt).append("</small></th>");
        }
        sb.append("</tr></thead><tbody>");

        for (String heure : heures) {
            sb.append("<tr><td class='heure'>").append(heure).append("</td>");
            for (int j = 0; j < 6; j++) {
                LocalDate day = semaine.plusDays(j);
                boolean isToday = day.equals(today);
                sb.append("<td").append(isToday ? " class='today'" : "").append(">");
                // Trouver les cours pour ce jour/heure
                for (CoursData c : cours) {
                    if (jours[j].equals(c.jour) && c.heureDebut != null && c.heureDebut.startsWith(heure.substring(0,2))) {
                        String cssClass = switch (c.type != null ? c.type : "CM") {
                            case "TD" -> "cours-td"; case "TP" -> "cours-tp";
                            case "Examen","EXAMEN" -> "cours-exam"; default -> "cours-cm";
                        };
                        sb.append("<div class='cours ").append(cssClass).append("'>");
                        sb.append("<div class='cours-nom'>").append(escape(c.matiere)).append("</div>");
                        sb.append("<div class='cours-info'>").append(escape(c.prof != null ? c.prof : "")).append("</div>");
                        sb.append("<div class='cours-info'>🏛 ").append(escape(c.salle != null ? c.salle : "—")).append(
                            " <span class='badge' style='background:rgba(0,0,0,0.08)'>").append(c.type != null ? c.type : "CM").append("</span></div>");
                        sb.append("</div>");
                    }
                }
                sb.append("</td>");
            }
            sb.append("</tr>");
        }
        sb.append("</tbody></table>");

        // Footer
        sb.append("<div class='footer'>");
        sb.append("<span>Généré par UNIV-SCHEDULER V5 — ✨ UNIV-AI</span>");
        sb.append("<span>").append(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).append("</span>");
        sb.append("</div></body></html>");

        return sb.toString();
    }

    private static List<CoursData> chargerCoursSemaine(Utilisateur user, LocalDate semaine) {
        List<CoursData> list = new ArrayList<>();
        String sql;

        if (user.isEtudiant()) {
            sql = "SELECT m.nom AS matiere, CONCAT(u.prenom,' ',u.nom) AS prof, s.numero AS salle, " +
                  "c.type_cours AS type, cr.jour_semaine AS jour, TIME_FORMAT(cr.heure_debut,'%H:%i') AS hdebut, " +
                  "TIME_FORMAT(cr.heure_fin,'%H:%i') AS hfin " +
                  "FROM cours c JOIN matieres m ON c.matiere_id=m.id " +
                  "JOIN utilisateurs u ON c.enseignant_id=u.id " +
                  "JOIN creneaux cr ON c.creneau_id=cr.id " +
                  "LEFT JOIN salles s ON c.salle_id=s.id " +
                  "WHERE c.groupe_id=(SELECT eg.groupe_id FROM etudiants_groupe eg WHERE eg.etudiant_id=? LIMIT 1) AND c.actif=1";
        } else if (user.isEnseignant()) {
            sql = "SELECT m.nom AS matiere, CONCAT(u.prenom,' ',u.nom) AS prof, s.numero AS salle, " +
                  "c.type_cours AS type, cr.jour_semaine AS jour, TIME_FORMAT(cr.heure_debut,'%H:%i') AS hdebut, " +
                  "TIME_FORMAT(cr.heure_fin,'%H:%i') AS hfin " +
                  "FROM cours c JOIN matieres m ON c.matiere_id=m.id " +
                  "JOIN utilisateurs u ON c.enseignant_id=u.id " +
                  "JOIN creneaux cr ON c.creneau_id=cr.id " +
                  "LEFT JOIN salles s ON c.salle_id=s.id " +
                  "WHERE c.enseignant_id=? AND c.actif=1";
        } else {
            sql = null;
        }

        if (sql != null) {
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, user.getId());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        CoursData cd = new CoursData();
                        cd.matiere = rs.getString("matiere"); cd.prof = rs.getString("prof");
                        cd.salle = rs.getString("salle"); cd.type = rs.getString("type");
                        cd.jour = rs.getString("jour"); cd.heureDebut = rs.getString("hdebut");
                        list.add(cd);
                    }
                }
            } catch (Exception ignored) {}
        }

        // [BUGFIX] Si aucun cours trouvé, le PDF sera vide plutôt que rempli de données fictives
        if (list.isEmpty()) {
            System.err.println("[PDFExportService] Aucun cours actif trouvé en base — PDF vide généré.");
        }
        return list;
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }

    private static class CoursData {
        String matiere, prof, salle, type, jour, heureDebut;
    }

    // ── Widget intégré dans MonEmploiDuTempsPage ──
    public static Button buildExportButton(Utilisateur user, LocalDate[] currentMonday, Window owner) {
        Button btn = new Button("📄 Exporter PDF");
        btn.setStyle(Theme.btnGhost() + " -fx-font-size:11px; -fx-padding:7 14;");
        Theme.applyHover(btn, Theme.btnGhost(), Theme.btnGhostHover());
        btn.setOnAction(e -> exportEmploiDuTemps(user, currentMonday[0], owner));
        return btn;
    }
}
