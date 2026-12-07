package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.util.Locale;

/**
 * Pill-shaped status badge with semantic tint colors for appointments, queue, billing, and users.
 */
public class StatusBadge extends JLabel {
    private Color badgeColor = DesignTokens.INFO;

    public StatusBadge(String text) {
        super(text != null ? text : "", SwingConstants.CENTER);
        setFont(DesignTokens.FONT_CAPTION_BOLD);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        setStatusText(text);
    }

    public void setStatusText(String text) {
        String s = text == null ? "" : text.trim().toUpperCase(Locale.ENGLISH);
        setText(s);
        this.badgeColor = resolveColor(s);
        setForeground(badgeColor);
        repaint();
    }

    public static Color resolveColor(String s) {
        switch (s) {
            case "COMPLETED":
            case "PAID":
            case "APPROVED":
            case "AVAILABLE":
            case "ACTIVE":
            case "TRUE":
            case "HEALTHY":
            case "READ":
                return DesignTokens.SUCCESS;
            case "BOOKED":
            case "CONFIRMED":
            case "CALLED":
            case "IN_CONSULTATION":
            case "RESCHEDULED":
            case "NORMAL":
                return DesignTokens.secondary();
            case "WAITING":
            case "CHECKED_IN":
            case "PARTIALLY_PAID":
            case "PENDING":
            case "ON_LEAVE":
            case "IN_SURGERY":
            case "UNREAD":
                return DesignTokens.WARNING;
            case "CANCELLED":
            case "NO_SHOW":
            case "UNPAID":
            case "REFUNDED":
            case "REJECTED":
            case "URGENT":
            case "INACTIVE":
            case "FALSE":
            case "SKIPPED":
            case "OFF_DUTY":
                return DesignTokens.DANGER;
            default:
                return DesignTokens.textSecondary();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(DesignTokens.softTint(badgeColor, DesignTokens.isDark() ? 48 : 30));
        g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 14, 14);
        g2.setColor(DesignTokens.softTint(badgeColor, 120));
        g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
        g2.dispose();
        super.paintComponent(g);
    }
}
