package hospital.ui.components;

import com.formdev.flatlaf.FlatClientProperties;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Reusable text field with placeholder support and consistent height/typography.
 */
public class ModernTextField extends JTextField {

    public ModernTextField(int columns) {
        this(columns, null);
    }

    public ModernTextField(int columns, String placeholder) {
        super(columns);
        init(placeholder);
    }

    public ModernTextField(String text, int columns) {
        super(text, columns);
        init(null);
    }

    private void init(String placeholder) {
        setFont(DesignTokens.FONT_BODY);
        setPreferredSize(new Dimension(Math.max(120, getPreferredSize().width), 34));
        if (placeholder != null && !placeholder.isEmpty()) {
            putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        }
    }
}
