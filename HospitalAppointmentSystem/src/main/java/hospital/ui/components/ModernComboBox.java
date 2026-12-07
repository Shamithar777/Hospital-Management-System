package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Reusable styled JComboBox with consistent height and typography.
 */
public class ModernComboBox<E> extends JComboBox<E> {

    public ModernComboBox() {
        super();
        init();
    }

    public ModernComboBox(E[] items) {
        super(items);
        init();
    }

    private void init() {
        setFont(DesignTokens.FONT_BODY);
        setPreferredSize(new Dimension(Math.max(130, getPreferredSize().width), 34));
    }
}
