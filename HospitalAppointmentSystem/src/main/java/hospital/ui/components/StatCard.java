package hospital.ui.components;

import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Enterprise KPI metric card with vector icon pill, large metric value, label, and optional trend badge.
 */
public class StatCard extends ModernCard {
    private final JLabel titleLabel;
    private final JLabel valueLabel;
    private final JLabel trendLabel;
    private final JPanel iconPill;
    private final Color accent;

    public StatCard(String title, AppIcons.Type iconType, Color accent) {
        super(new BorderLayout(10, 6), DesignTokens.RADIUS_CARD);
        this.accent = accent;
        setAccentStripe(accent);
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 14));

        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);

        titleLabel = new JLabel(title.toUpperCase());
        titleLabel.setFont(DesignTokens.FONT_CAPTION_BOLD);
        titleLabel.setForeground(DesignTokens.textSecondary());

        iconPill = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(DesignTokens.softTint(accent, 36));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        iconPill.setOpaque(false);
        iconPill.setPreferredSize(new Dimension(32, 32));
        iconPill.add(new JLabel(AppIcons.of(iconType, 18, accent)));

        topRow.add(titleLabel, BorderLayout.CENTER);
        topRow.add(iconPill, BorderLayout.EAST);

        JPanel bottomRow = new JPanel(new BorderLayout(8, 0));
        bottomRow.setOpaque(false);

        valueLabel = new JLabel("0");
        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        valueLabel.setForeground(DesignTokens.textMain());

        trendLabel = new JLabel("");
        trendLabel.setFont(DesignTokens.FONT_CAPTION_BOLD);
        trendLabel.setForeground(accent);
        trendLabel.setVerticalAlignment(SwingConstants.BOTTOM);

        bottomRow.add(valueLabel, BorderLayout.WEST);
        bottomRow.add(trendLabel, BorderLayout.EAST);

        add(topRow, BorderLayout.NORTH);
        add(bottomRow, BorderLayout.SOUTH);
    }

    public void setMetric(String value, String trend) {
        valueLabel.setText(value);
        valueLabel.setFont(new Font("SansSerif", Font.BOLD,
                value != null && value.length() > 10 ? 17 : 21));
        trendLabel.setText(trend != null ? trend : "");
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (titleLabel != null) titleLabel.setForeground(DesignTokens.textSecondary());
        if (valueLabel != null) valueLabel.setForeground(DesignTokens.textMain());
        if (trendLabel != null && accent != null) trendLabel.setForeground(accent);
    }
}
