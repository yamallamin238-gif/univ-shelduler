package com.univ.univscheduler;

import java.util.ArrayList;
import java.util.List;

/**
 * Singleton gérant le thème de l'application.
 * Par défaut : thème CLAIR bleu (#3D7EFF).
 * Toggle disponible pour passer en mode sombre.
 */
public class ThemeManager {

    private int accentIndex = 0;
    public int  getAccentIndex()          { return accentIndex; }
    public void setAccentIndex(int idx)   { this.accentIndex = idx; }

    public enum Mode { DARK, LIGHT }

    private static ThemeManager instance;
    private Mode currentMode = Mode.LIGHT;   // ← CLAIR par défaut
    private final List<Runnable> listeners = new ArrayList<>();

    private ThemeManager() { apply(); }

    public static ThemeManager getInstance() {
        if (instance == null) instance = new ThemeManager();
        return instance;
    }

    public boolean isDark()  { return currentMode == Mode.DARK; }
    public Mode    getMode() { return currentMode; }

    public void toggle() {
        currentMode = isDark() ? Mode.LIGHT : Mode.DARK;
        apply();
        listeners.forEach(Runnable::run);
    }

    public void addListener(Runnable r)    { listeners.add(r); }
    public void removeListener(Runnable r) { listeners.remove(r); }

    public void setAccent(String hexColor) {
        Theme.ACCENT = hexColor;
        listeners.forEach(Runnable::run);
    }

    private void apply() {
        if (currentMode == Mode.LIGHT) {
            // ── THÈME CLAIR — fond blanc/bleu, texte sombre ──
            Theme.BG         = "#F0F4FF";
            Theme.SURFACE    = "#FFFFFF";
            Theme.SURFACE2   = "#E8EFFF";
            Theme.SURFACE3   = "#D6E4FF";
            Theme.BORDER     = "#C2D4F8";
            Theme.TEXT       = "#0D1E3D";
            Theme.TEXT2      = "#2A4A80";
            Theme.TEXT3      = "#6B8CC4";
            Theme.SIDEBAR_BG = "#FFFFFF";
            Theme.TOPBAR_BG  = "rgba(255,255,255,0.97)";
            Theme.CARD_SHADOW= "rgba(61,126,255,0.10)";
        } else {
            // ── THÈME SOMBRE — bleu nuit, conservé en option ──
            Theme.BG         = "#060D1F";
            Theme.SURFACE    = "#0C1830";
            Theme.SURFACE2   = "#102040";
            Theme.SURFACE3   = "#162850";
            Theme.BORDER     = "#1E3464";
            Theme.TEXT       = "#DCE8FF";
            Theme.TEXT2      = "#7A9FE0";
            Theme.TEXT3      = "#3A5888";
            Theme.SIDEBAR_BG = "#0C1830";
            Theme.TOPBAR_BG  = "rgba(6,13,31,0.97)";
            Theme.CARD_SHADOW= "rgba(0,0,0,0.40)";
        }
    }
}
