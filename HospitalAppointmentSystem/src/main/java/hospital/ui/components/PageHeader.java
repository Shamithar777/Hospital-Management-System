package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Standardized page header featuring title, subtitle, and right-aligned action bar.
 */
public class PageHeader extends JPanel {
    private final JLabel titleLabel;
    private final JLabel subtitleLabel;
    private final JPanel actionsPanel;

    public PageHeader(String title, String subtitle) {
        setLayout(new BorderLayout(12, 4));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));

        JPanel left = new JPanel(new GridLayout(2, 1, 0, 2));
        left.setOpaque(false);

        titleLabel = new JLabel(title);
        titleLabel.setFont(DesignTokens.FONT_H1);
        titleLabel.setForeground(DesignTokens.textMain());

        subtitleLabel = new JLabel(subtitle != null ? subtitle : "");
        subtitleLabel.setFont(DesignTokens.FONT_BODY);
        subtitleLabel.setForeground(DesignTokens.textSecondary());

        left.add(titleLabel);
        left.add(subtitleLabel);

        actionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionsPanel.setOpaque(false);

        add(left, BorderLayout.WEST);
        add(actionsPanel, BorderLayout.EAST);
    }

    public void addAction(Component c) {
        actionsPanel.add(c);
    }

    public JPanel getActionsPanel() {
        return actionsPanel;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (titleLabel != null) titleLabel.setForeground(DesignTokens.textMain());
        if (subtitleLabel != null) subtitleLabel.setForeground(DesignTokens.textSecondary());
    }
}
