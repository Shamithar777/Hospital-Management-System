package hospital.ui.theme;

import hospital.ui.ThemeManager;
import java.awt.*;

/**
 * Centralized HAMS 3.0 design tokens for colors, typography, spacing, and radii.
 * Avoids hardcoding theme colors across UI panels and components.
 */
public final class DesignTokens {
    // Dark Theme Tokens
    public static final Color DARK_BG_MAIN = Color.decode("#0B1120");
    public static final Color DARK_BG_SIDEBAR = Color.decode("#111C30");
    public static final Color DARK_BG_CARD = Color.decode("#17243A");
    public static final Color DARK_BG_ELEVATED = Color.decode("#1E293B");
    public static final Color DARK_BORDER = Color.decode("#26354D");
    public static final Color DARK_PRIMARY = Color.decode("#14B8A6");
    public static final Color DARK_SECONDARY = Color.decode("#38BDF8");
    public static final Color DARK_TEXT_MAIN = Color.decode("#F1F5F9");
    public static final Color DARK_TEXT_SECONDARY = Color.decode("#94A3B8");

    // Light Theme Tokens
    public static final Color LIGHT_BG_MAIN = Color.decode("#F5F7FB");
    public static final Color LIGHT_BG_SIDEBAR = Color.decode("#FFFFFF");
    public static final Color LIGHT_BG_CARD = Color.decode("#FFFFFF");
    public static final Color LIGHT_BG_ELEVATED = Color.decode("#F1F5F9");
    public static final Color LIGHT_BORDER = Color.decode("#E2E8F0");
    public static final Color LIGHT_PRIMARY = Color.decode("#0D9488");
    public static final Color LIGHT_SECONDARY = Color.decode("#0284C7");
    public static final Color LIGHT_TEXT_MAIN = Color.decode("#172033");
    public static final Color LIGHT_TEXT_SECONDARY = Color.decode("#64748B");

    // Semantic Tokens
    public static final Color SUCCESS = Color.decode("#10B981");
    public static final Color WARNING = Color.decode("#F59E0B");
    public static final Color DANGER = Color.decode("#EF4444");
    public static final Color INFO = Color.decode("#3B82F6");
    public static final Color PURPLE = Color.decode("#8B5CF6");

    // Radii & Spacing
    public static final int RADIUS_CARD = 12;
    public static final int RADIUS_INPUT = 8;
    public static final int SPACE_XS = 4;
    public static final int SPACE_SM = 8;
    public static final int SPACE_MD = 14;
    public static final int SPACE_LG = 20;

    // Typography
    public static final Font FONT_HERO = new Font("SansSerif", Font.BOLD, 24);
    public static final Font FONT_H1 = new Font("SansSerif", Font.BOLD, 20);
    public static final Font FONT_H2 = new Font("SansSerif", Font.BOLD, 15);
    public static final Font FONT_H3 = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_CAPTION = new Font("SansSerif", Font.PLAIN, 11);
    public static final Font FONT_CAPTION_BOLD = new Font("SansSerif", Font.BOLD, 11);
    public static final Font FONT_MONO = new Font("Monospaced", Font.PLAIN, 12);

    private DesignTokens() {}

    public static boolean isDark() {
        return ThemeManager.isDarkMode();
    }

    public static Color bgMain() {
        return isDark() ? DARK_BG_MAIN : LIGHT_BG_MAIN;
    }

    public static Color bgSidebar() {
        return isDark() ? DARK_BG_SIDEBAR : LIGHT_BG_SIDEBAR;
    }

    public static Color bgCard() {
        return isDark() ? DARK_BG_CARD : LIGHT_BG_CARD;
    }

    public static Color bgElevated() {
        return isDark() ? DARK_BG_ELEVATED : LIGHT_BG_ELEVATED;
    }

    public static Color border() {
        return isDark() ? DARK_BORDER : LIGHT_BORDER;
    }

    public static Color primary() {
        return isDark() ? DARK_PRIMARY : LIGHT_PRIMARY;
    }

    public static Color secondary() {
        return isDark() ? DARK_SECONDARY : LIGHT_SECONDARY;
    }

    public static Color textMain() {
        return isDark() ? DARK_TEXT_MAIN : LIGHT_TEXT_MAIN;
    }

    public static Color textSecondary() {
        return isDark() ? DARK_TEXT_SECONDARY : LIGHT_TEXT_SECONDARY;
    }

    public static Color rowAlt() {
        return isDark() ? new Color(26, 40, 64) : new Color(248, 250, 252);
    }

    public static Color selectionBg() {
        return isDark() ? new Color(20, 184, 166, 65) : new Color(13, 148, 136, 40);
    }

    public static Color softTint(Color accent, int alpha) {
        return new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), alpha);
    }
}
