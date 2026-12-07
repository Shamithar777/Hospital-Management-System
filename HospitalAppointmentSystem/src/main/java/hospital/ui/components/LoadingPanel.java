package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Reusable non-blocking loading indicator panel for background SwingWorker tasks.
 */
public class LoadingPanel extends JPanel {
    private final JLabel messageLabel;
    private final JProgressBar bar;

    public LoadingPanel(String message) {
        setLayout(new GridBagLayout());
        setOpaque(false);

        JPanel box = new JPanel(new BorderLayout(0, 10));
        box.setOpaque(false);

        messageLabel = new JLabel(message != null ? message : "Loading data...", SwingConstants.CENTER);
        messageLabel.setFont(DesignTokens.FONT_BODY_BOLD);
        messageLabel.setForeground(DesignTokens.textSecondary());

        bar = new JProgressBar();
        bar.setIndeterminate(true);
        bar.setPreferredSize(new Dimension(220, 6));

        box.add(messageLabel, BorderLayout.NORTH);
        box.add(bar, BorderLayout.CENTER);
        add(box);
    }

    public void setMessage(String msg) {
        messageLabel.setText(msg);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (messageLabel != null) {
            messageLabel.setForeground(DesignTokens.textSecondary());
        }
    }
}
