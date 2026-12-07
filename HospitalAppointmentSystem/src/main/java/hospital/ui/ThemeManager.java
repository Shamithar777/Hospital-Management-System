package hospital.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Centralized FlatLaf theme manager supporting HAMS 3.0 Dark Navy/Teal and Light modes,
 * with listener notifications so custom panels and JFreeChart components stay synchronized.
 */
public final class ThemeManager {
    public static final Color NAVY_DARK = DesignTokens.DARK_BG_MAIN;
    public static final Color NAVY_SIDEBAR = DesignTokens.DARK_BG_SIDEBAR;
    public static final Color TEAL_ACCENT = DesignTokens.DARK_PRIMARY;
    public static final Color BLUE_ACCENT = DesignTokens.INFO;
    public static final Color AMBER_ACCENT = DesignTokens.WARNING;
    public static final Color RED_ACCENT = DesignTokens.DANGER;
    public static final Color GREEN_ACCENT = DesignTokens.SUCCESS;
    public static final Color PURPLE_ACCENT = DesignTokens.PURPLE;

    private static boolean darkMode = true;
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private ThemeManager() {}

    public static void applyInitialTheme() {
        applyTheme(true);
    }

    public static void applyTheme(boolean dark) {
        darkMode = dark;
        try {
            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", DesignTokens.RADIUS_INPUT);
            UIManager.put("TextComponent.arc", DesignTokens.RADIUS_INPUT);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("Table.rowHeight", 32);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("TabbedPane.showTabSeparators", true);

            if (dark) {
                UIManager.put("Panel.background", DesignTokens.DARK_BG_MAIN);
                UIManager.put("Table.background", DesignTokens.DARK_BG_CARD);
                UIManager.put("Table.alternateRowColor", new Color(26, 40, 64));
                UIManager.put("TableHeader.background", DesignTokens.DARK_BG_SIDEBAR);
                UIManager.put("TableHeader.foreground", DesignTokens.DARK_TEXT_MAIN);
                UIManager.put("Component.borderColor", DesignTokens.DARK_BORDER);
                UIManager.put("Component.focusColor", DesignTokens.DARK_PRIMARY);
                FlatDarkLaf.setup();
            } else {
                UIManager.put("Panel.background", DesignTokens.LIGHT_BG_MAIN);
                UIManager.put("Table.background", DesignTokens.LIGHT_BG_CARD);
                UIManager.put("Table.alternateRowColor", new Color(248, 250, 252));
                UIManager.put("TableHeader.background", new Color(241, 245, 249));
                UIManager.put("TableHeader.foreground", DesignTokens.LIGHT_TEXT_MAIN);
                UIManager.put("Component.borderColor", DesignTokens.LIGHT_BORDER);
                UIManager.put("Component.focusColor", DesignTokens.LIGHT_PRIMARY);
                FlatLightLaf.setup();
            }
        } catch (Exception ignored) {}
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static void addThemeListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void removeThemeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    public static void toggleTheme(Component root) {
        applyTheme(!darkMode);
        if (root != null) {
            Window w = SwingUtilities.getWindowAncestor(root);
            SwingUtilities.updateComponentTreeUI(w != null ? w : root);
        }
        for (Runnable r : LISTENERS) {
            try {
                r.run();
            } catch (Exception ignored) {}
        }
    }

    public static JButton primaryButton(String text, Color bg) {
        JButton b = new JButton(text);
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(DesignTokens.FONT_BODY_BOLD);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
