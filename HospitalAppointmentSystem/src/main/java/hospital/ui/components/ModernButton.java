package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Reusable styled button supporting semantic variants, icons, and FlatLaf rounded styling.
 */
public class ModernButton extends JButton {

    public enum Variant {
        PRIMARY, SECONDARY, SUCCESS, WARNING, DANGER, GHOST
    }

    private final Variant variant;

    public ModernButton(String text) {
        this(text, Variant.PRIMARY, null);
    }

    public ModernButton(String text, Variant variant) {
        this(text, variant, null);
    }

    public ModernButton(String text, Variant variant, Icon icon) {
        super(text, icon);
        this.variant = variant;
        setFont(DesignTokens.FONT_BODY_BOLD);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setMargin(new Insets(7, 14, 7, 14));
        setIconTextGap(7);
        applyVariantStyle();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (variant != null) {
            applyVariantStyle();
        }
    }

    private void applyVariantStyle() {
        switch (variant) {
            case PRIMARY:
                setBackground(DesignTokens.primary());
                setForeground(Color.WHITE);
                setOpaque(true);
                break;
            case SECONDARY:
                setBackground(DesignTokens.INFO);
                setForeground(Color.WHITE);
                setOpaque(true);
                break;
            case SUCCESS:
                setBackground(DesignTokens.SUCCESS);
                setForeground(Color.WHITE);
                setOpaque(true);
                break;
            case WARNING:
                setBackground(DesignTokens.WARNING);
                setForeground(Color.WHITE);
                setOpaque(true);
                break;
            case DANGER:
                setBackground(DesignTokens.DANGER);
                setForeground(Color.WHITE);
                setOpaque(true);
                break;
            case GHOST:
                setBackground(DesignTokens.bgElevated());
                setForeground(DesignTokens.textMain());
                setOpaque(true);
                break;
        }
    }
}
