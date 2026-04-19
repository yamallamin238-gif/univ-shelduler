package com.univ.univscheduler;

/**
 * Classe utilitaire centralisant tous les styles CSS JavaFX.
 * Thème lumineux basé sur #3D7EFF — fond blanc/bleu clair, accent bleu vif.
 */
public class Theme {

    // ─── COULEURS MUTABLES ───
    public static String BG         = "#F0F4FF";
    public static String SURFACE    = "#FFFFFF";
    public static String SURFACE2   = "#E8EFFF";
    public static String SURFACE3   = "#D6E4FF";
    public static String BORDER     = "#C2D4F8";
    public static String TEXT       = "#0D1E3D";
    public static String TEXT2      = "#2A4A80";
    public static String TEXT3      = "#6B8CC4";
    public static String SIDEBAR_BG = "#FFFFFF";
    public static String TOPBAR_BG  = "rgba(255,255,255,0.97)";
    public static String CARD_SHADOW= "rgba(61,126,255,0.10)";

    // ─── COULEURS FIXES ───
    public static String ACCENT       = "#3D7EFF";
    public static final String ACCENT2 = "#00C2A8";
    public static final String ACCENT3 = "#FF6B35";
    public static final String ACCENT4 = "#7C3AED";
    public static final String GREEN   = "#059669";
    public static final String RED     = "#DC2626";
    public static final String YELLOW  = "#D97706";

    // ─── NIVEAUX ───
    public static final String[] NIVEAUX       = {"L1","L2","L3","M1","M2"};
    public static final String[] NIVEAUX_LABEL = {"Licence 1","Licence 2","Licence 3","Master 1","Master 2"};

    public static String niveauLabel(String code) {
        return switch (code != null ? code : "") {
            case "L1" -> "Licence 1"; case "L2" -> "Licence 2"; case "L3" -> "Licence 3";
            case "M1" -> "Master 1";  case "M2" -> "Master 2";
            default   -> code != null ? code : "—";
        };
    }
    public static String niveauColor(String code) {
        return switch (code != null ? code : "") {
            case "L1" -> ACCENT; case "L2" -> ACCENT2; case "L3" -> ACCENT3;
            case "M1" -> ACCENT4; case "M2" -> GREEN;  default   -> TEXT2;
        };
    }

    // ─── SCÈNE ───
    public static String scene() { return "-fx-background-color:" + BG + ";"; }

    // ─── SIDEBAR ───
    public static String sidebar() {
        return "-fx-background-color:" + SIDEBAR_BG + "; -fx-border-color:" + BORDER +
               "; -fx-border-width:0 1 0 0; -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.08),12,0,2,0);";
    }
    public static String sidebarLabel() {
        return "-fx-font-size:9px; -fx-font-weight:800; -fx-text-fill:" + TEXT3 + "; -fx-padding:8 0 4 8;";
    }
    public static String navItem() {
        return "-fx-background-color:transparent; -fx-text-fill:" + TEXT2 +
               "; -fx-font-size:13px; -fx-font-weight:500; -fx-alignment:CENTER_LEFT; -fx-padding:9 12; -fx-background-radius:8; -fx-cursor:hand;";
    }
    public static String navItemHover() {
        return "-fx-background-color:" + SURFACE2 + "; -fx-text-fill:" + TEXT +
               "; -fx-font-size:13px; -fx-font-weight:600; -fx-alignment:CENTER_LEFT; -fx-padding:9 12; -fx-background-radius:8; -fx-cursor:hand;";
    }
    public static String navItemActive() {
        return "-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + ACCENT +
               "; -fx-font-size:13px; -fx-font-weight:700; -fx-alignment:CENTER_LEFT; -fx-padding:9 12; -fx-background-radius:8;" +
               " -fx-border-color:rgba(61,126,255,0.4); -fx-border-radius:8; -fx-border-width:0 0 0 3; -fx-cursor:hand;";
    }

    // ─── TOPBAR ───
    public static String topbar() {
        return "-fx-background-color:" + TOPBAR_BG + "; -fx-border-color:" + BORDER +
               "; -fx-border-width:0 0 1 0; -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.07),8,0,0,2);";
    }
    public static String topbarTitle() {
        return "-fx-font-family:'Arial Black'; -fx-font-size:16px; -fx-font-weight:900; -fx-text-fill:" + TEXT + ";";
    }

    // ─── CARDS ───
    public static String card() {
        return "-fx-background-color:" + SURFACE + "; -fx-background-radius:14; -fx-border-color:" + BORDER +
               "; -fx-border-radius:14; -fx-border-width:1; -fx-effect:dropshadow(gaussian," + CARD_SHADOW + ",14,0,0,4);";
    }
    public static String cardHeader() {
        return "-fx-border-color:transparent transparent " + BORDER + " transparent; -fx-border-width:0 0 1 0; -fx-padding:14 18 12 18;";
    }

    // ─── KPI ───
    public static String kpiValue(String color) {
        return "-fx-font-family:'Arial Black'; -fx-font-size:34px; -fx-font-weight:900; -fx-text-fill:" + color + ";";
    }
    public static String kpiLabel()            { return "-fx-font-size:10px; -fx-font-weight:700; -fx-text-fill:" + TEXT3 + ";"; }
    public static String kpiCard(String glow)  {
        return "-fx-background-color:" + SURFACE + "; -fx-background-radius:14; -fx-border-color:" + BORDER +
               "; -fx-border-radius:14; -fx-border-width:1; -fx-effect:dropshadow(gaussian," + glow + ",18,0,0,4);";
    }

    // ─── TITRES ───
    public static String title(int size) {
        return "-fx-font-family:'Arial Black'; -fx-font-size:" + size + "px; -fx-font-weight:900; -fx-text-fill:" + TEXT + ";";
    }
    public static String subtitle() { return "-fx-font-size:12px; -fx-text-fill:" + TEXT3 + ";"; }

    // ─── BOUTONS ───
    public static String btnPrimary() {
        return "-fx-background-color:" + ACCENT + "; -fx-text-fill:white; -fx-font-size:13px; -fx-font-weight:700;" +
               " -fx-padding:10 22; -fx-background-radius:10; -fx-cursor:hand;" +
               " -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.35),12,0,0,3);";
    }
    public static String btnPrimaryHover() {
        return "-fx-background-color:#2A6AE8; -fx-text-fill:white; -fx-font-size:13px; -fx-font-weight:700;" +
               " -fx-padding:10 22; -fx-background-radius:10; -fx-cursor:hand;" +
               " -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.55),18,0,0,4);";
    }
    public static String btnGhost() {
        return "-fx-background-color:transparent; -fx-text-fill:" + TEXT2 + "; -fx-font-size:12px; -fx-font-weight:600;" +
               " -fx-padding:8 16; -fx-background-radius:9; -fx-cursor:hand; -fx-border-color:" + BORDER +
               "; -fx-border-radius:9; -fx-border-width:1;";
    }
    public static String btnGhostHover() {
        return "-fx-background-color:" + SURFACE2 + "; -fx-text-fill:" + ACCENT + "; -fx-font-size:12px; -fx-font-weight:700;" +
               " -fx-padding:8 16; -fx-background-radius:9; -fx-cursor:hand; -fx-border-color:rgba(61,126,255,0.5); -fx-border-radius:9; -fx-border-width:1;";
    }
    public static String btnDanger() {
        return "-fx-background-color:rgba(220,38,38,0.08); -fx-text-fill:" + RED + "; -fx-font-size:12px; -fx-font-weight:700;" +
               " -fx-padding:8 16; -fx-background-radius:9; -fx-cursor:hand; -fx-border-color:rgba(220,38,38,0.3); -fx-border-radius:9; -fx-border-width:1;";
    }
    public static String btnDangerHover() {
        return "-fx-background-color:rgba(220,38,38,0.18); -fx-text-fill:" + RED + "; -fx-font-size:12px; -fx-font-weight:700;" +
               " -fx-padding:8 16; -fx-background-radius:9; -fx-cursor:hand; -fx-border-color:rgba(220,38,38,0.5); -fx-border-radius:9; -fx-border-width:1;";
    }
    public static String btnSuccess() {
        return "-fx-background-color:rgba(5,150,105,0.10); -fx-text-fill:" + GREEN + "; -fx-font-size:12px; -fx-font-weight:700;" +
               " -fx-padding:8 16; -fx-background-radius:9; -fx-cursor:hand; -fx-border-color:rgba(5,150,105,0.3); -fx-border-radius:9; -fx-border-width:1;";
    }
    public static String btnLogout() {
        return "-fx-background-color:rgba(220,38,38,0.07); -fx-text-fill:" + RED + "; -fx-font-size:12px; -fx-font-weight:700;" +
               " -fx-padding:9 16; -fx-background-radius:9; -fx-cursor:hand; -fx-max-width:infinity; -fx-alignment:CENTER_LEFT;" +
               " -fx-border-color:rgba(220,38,38,0.2); -fx-border-radius:9; -fx-border-width:1;";
    }

    // ─── THÈME TOGGLE ───
    public static String btnThemeToggle() {
        return "-fx-background-color:" + SURFACE2 + "; -fx-text-fill:" + TEXT + "; -fx-font-size:14px; -fx-font-weight:700;" +
               " -fx-padding:6 14; -fx-background-radius:20; -fx-cursor:hand; -fx-border-color:" + BORDER + "; -fx-border-radius:20; -fx-border-width:1;";
    }
    public static String themeToggleIcon()  { return ThemeManager.getInstance().isDark() ? "☀️" : "🌙"; }
    public static String themeToggleLabel() { return ThemeManager.getInstance().isDark() ? "Mode clair" : "Mode sombre"; }

    // ─── CHAMPS ───
    public static String field() {
        return "-fx-background-color:" + SURFACE + "; -fx-border-color:" + BORDER +
               "; -fx-border-radius:10; -fx-background-radius:10; -fx-border-width:1.5;" +
               " -fx-padding:10 14; -fx-font-size:13px; -fx-text-fill:" + TEXT + "; -fx-prompt-text-fill:" + TEXT3 + ";";
    }
    public static String fieldFocus() {
        return "-fx-background-color:" + SURFACE + "; -fx-border-color:" + ACCENT +
               "; -fx-border-radius:10; -fx-background-radius:10; -fx-border-width:2;" +
               " -fx-padding:10 14; -fx-font-size:13px; -fx-text-fill:" + TEXT + "; -fx-prompt-text-fill:" + TEXT3 +
               "; -fx-effect:dropshadow(gaussian,rgba(61,126,255,0.20),10,0,0,0);";
    }
    public static String label() { return "-fx-font-size:11px; -fx-font-weight:700; -fx-text-fill:" + TEXT2 + ";"; }

    // ─── TABLES ───
    public static String table() {
        return "-fx-background-color:" + SURFACE + "; -fx-border-color:" + BORDER + "; -fx-border-radius:10; -fx-background-radius:10;";
    }

    // ─── BADGES ───
    public static String badgeGreen()  { return "-fx-background-color:rgba(5,150,105,0.12);  -fx-text-fill:" + GREEN   + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:20;"; }
    public static String badgeRed()    { return "-fx-background-color:rgba(220,38,38,0.12);  -fx-text-fill:" + RED     + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:20;"; }
    public static String badgeBlue()   { return "-fx-background-color:rgba(61,126,255,0.12); -fx-text-fill:" + ACCENT  + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:20;"; }
    public static String badgeYellow() { return "-fx-background-color:rgba(217,119,6,0.12);  -fx-text-fill:" + YELLOW  + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:20;"; }
    public static String badgePurple() { return "-fx-background-color:rgba(124,58,237,0.12); -fx-text-fill:" + ACCENT4 + "; -fx-font-size:11px; -fx-font-weight:700; -fx-padding:3 9; -fx-background-radius:20;"; }

    // ─── EMPLOI DU TEMPS ───
    public static String eventCM()   { return "-fx-background-color:rgba(61,126,255,0.10); -fx-background-radius:8; -fx-border-color:" + ACCENT  + "; -fx-border-width:0 0 0 3; -fx-padding:7 9;"; }
    public static String eventTD()   { return "-fx-background-color:rgba(0,194,168,0.10);  -fx-background-radius:8; -fx-border-color:" + ACCENT2 + "; -fx-border-width:0 0 0 3; -fx-padding:7 9;"; }
    public static String eventTP()   { return "-fx-background-color:rgba(255,107,53,0.10); -fx-background-radius:8; -fx-border-color:" + ACCENT3 + "; -fx-border-width:0 0 0 3; -fx-padding:7 9;"; }
    public static String eventExam() { return "-fx-background-color:rgba(220,38,38,0.10);  -fx-background-radius:8; -fx-border-color:" + RED     + "; -fx-border-width:0 0 0 3; -fx-padding:7 9;"; }
    public static String getEventStyle(String type) {
        if (type == null) return eventCM();
        return switch (type.toUpperCase()) { case "TD" -> eventTD(); case "TP" -> eventTP(); case "EXAM" -> eventExam(); default -> eventCM(); };
    }
    public static String getEventTextColor(String type) {
        if (type == null) return ACCENT;
        return switch (type.toUpperCase()) { case "TD" -> ACCENT2; case "TP" -> ACCENT3; case "EXAM" -> RED; default -> ACCENT; };
    }

    // ─── AVATAR ───
    public static String avatar() {
        return "-fx-background-color:linear-gradient(to bottom right," + ACCENT + ",#5B9FFF);" +
               " -fx-background-radius:10; -fx-font-size:14px; -fx-font-weight:900; -fx-text-fill:white; -fx-alignment:center;";
    }

    // ─── SCROLL / SÉPARATEUR ───
    public static String scrollPane() { return "-fx-background-color:transparent; -fx-background:transparent; -fx-border-color:transparent;"; }
    public static String separator()  { return "-fx-background-color:" + BORDER + "; -fx-pref-height:1;"; }

    // ─── UTILITAIRES ───
    public static void applyHover(javafx.scene.control.Button btn, String normal, String hover) {
        btn.setStyle(normal);
        btn.setOnMouseEntered(e -> btn.setStyle(hover));
        btn.setOnMouseExited(e  -> btn.setStyle(normal));
    }
    public static void applyFieldFocus(javafx.scene.control.TextField f)    { f.setStyle(field()); f.focusedProperty().addListener((o,ov,n)->f.setStyle(n?fieldFocus():field())); }
    public static void applyFieldFocus(javafx.scene.control.PasswordField f){ f.setStyle(field()); f.focusedProperty().addListener((o,ov,n)->f.setStyle(n?fieldFocus():field())); }
    public static void applyFieldFocus(javafx.scene.control.ComboBox<?> c)  { c.setStyle(field()); }

    public static String sidebarBrand() { return "-fx-font-family:'Arial Black'; -fx-font-size:20px; -fx-font-weight:900; -fx-text-fill:" + TEXT + ";"; }
    public static String sidebarSub()   { return "-fx-font-size:10px; -fx-text-fill:" + TEXT3 + "; -fx-font-weight:600;"; }
}
