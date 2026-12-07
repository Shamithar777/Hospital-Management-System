package hospital.ui.components;

import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Clean centered empty-state view displayed when a table or list has zero matching records.
 */
public class EmptyStatePanel extends JPanel {
    private final JLabel titleLabel;
    private final JLabel subtitleLabel;

    public EmptyStatePanel(String title, String subtitle) {
        setLayout(new GridBagLayout());
        setOpaque(false);

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setOpaque(false);

        JLabel icon = new JLabel(AppIcons.of(AppIcons.Type.SEARCH, 36, DesignTokens.textSecondary()));
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);

        titleLabel = new JLabel(title != null ? title : "No records found");
        titleLabel.setFont(DesignTokens.FONT_H2);
        titleLabel.setForeground(DesignTokens.textMain());
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        subtitleLabel = new JLabel(subtitle != null ? subtitle : "Try adjusting your search or filter criteria.");
        subtitleLabel.setFont(DesignTokens.FONT_BODY);
        subtitleLabel.setForeground(DesignTokens.textSecondary());
        subtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        box.add(icon);
        box.add(Box.createVerticalStrut(10));
        box.add(titleLabel);
        box.add(Box.createVerticalStrut(4));
        box.add(subtitleLabel);
        add(box);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (titleLabel != null) titleLabel.setForeground(DesignTokens.textMain());
        if (subtitleLabel != null) subtitleLabel.setForeground(DesignTokens.textSecondary());
    }
}
