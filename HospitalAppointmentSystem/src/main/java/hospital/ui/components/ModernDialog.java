package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Reusable styled modal dialog helper with consistent header, body padding, and OK/Cancel actions.
 */
public class ModernDialog extends JDialog {
    private boolean confirmed = false;

    public ModernDialog(Component parent, String title, JComponent content) {
        this(parent, title, content, "Save", "Cancel");
    }

    public ModernDialog(Component parent, String title, JComponent content, String confirmText, String cancelText) {
        super(parent != null ? SwingUtilities.getWindowAncestor(parent) : null, title, ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout(0, 12));
        getContentPane().setBackground(DesignTokens.bgMain());

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(DesignTokens.bgSidebar());
        header.setBorder(new EmptyBorder(14, 18, 14, 18));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(DesignTokens.FONT_H2);
        titleLbl.setForeground(DesignTokens.textMain());
        header.add(titleLbl, BorderLayout.WEST);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(4, 18, 4, 18));
        body.add(content, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(0, 18, 6, 18));

        ModernButton cancelBtn = new ModernButton(cancelText, ModernButton.Variant.GHOST);
        ModernButton okBtn = new ModernButton(confirmText, ModernButton.Variant.PRIMARY);
        cancelBtn.addActionListener(e -> {
            confirmed = false;
            dispose();
        });
        okBtn.addActionListener(e -> {
            confirmed = true;
            dispose();
        });
        getRootPane().setDefaultButton(okBtn);
        footer.add(cancelBtn);
        footer.add(okBtn);

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        pack();
        setMinimumSize(new Dimension(Math.max(420, getWidth()), getHeight()));
        setLocationRelativeTo(parent);
    }

    public boolean showDialog() {
        setVisible(true);
        return confirmed;
    }
}
