package hospital.ui.panels;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Base class for all MainFrame content panels. Provides SwingWorker helper
 * so database queries never block the Swing Event Dispatch Thread (EDT)
 * and keeps panel backgrounds synchronized with DesignTokens.
 */
public abstract class BasePanel extends JPanel {

    protected BasePanel() {
        setLayout(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        setBackground(DesignTokens.bgMain());
    }

    public abstract void refreshData();

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(DesignTokens.bgMain());
    }

    protected <T> void runAsync(Supplier<T> backgroundTask, Consumer<T> onSuccess) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return backgroundTask.get();
            }

            @Override
            protected void done() {
                try {
                    T result = get();
                    if (onSuccess != null) onSuccess.accept(result);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(BasePanel.this,
                            cause.getMessage(), "Operation Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    protected JLabel sectionTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(DesignTokens.FONT_H1);
        l.setForeground(DesignTokens.textMain());
        return l;
    }
}
