package hospital.ui.components;

import com.formdev.flatlaf.FlatClientProperties;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;

/**
 * Search input field with leading search icon and clear button via FlatLaf client properties.
 */
public class SearchField extends ModernTextField {

    public SearchField(int columns, String placeholder) {
        super(columns, placeholder);
        putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                AppIcons.themed(AppIcons.Type.SEARCH, 15));
        putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        setMinimumSize(new Dimension(160, 34));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                AppIcons.themed(AppIcons.Type.SEARCH, 15));
    }
}
