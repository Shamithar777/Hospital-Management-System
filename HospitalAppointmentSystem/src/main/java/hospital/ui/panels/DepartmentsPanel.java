package hospital.ui.panels;

import hospital.dao.DepartmentDao;
import hospital.model.Department;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Department Management module.
 */
public class DepartmentsPanel extends BasePanel {
    private final DepartmentDao departmentDao = new DepartmentDao();
    private ModernTextField nameField, descField, feeField;
    private JCheckBox activeCheck;
    private ModernTable table;
    private Integer selectedId = null;

    public DepartmentsPanel() {
        PageHeader header = new PageHeader(
                "Department Management",
                "Configure clinical specialties, descriptions, default fees, and status");
        ModernButton refreshBtn = new ModernButton("Refresh", ModernButton.Variant.GHOST,
                AppIcons.themed(AppIcons.Type.REFRESH, 14));
        refreshBtn.addActionListener(e -> refreshData());
        header.addAction(refreshBtn);
        add(header, BorderLayout.NORTH);

        ModernCard form = new ModernCard(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 8, 5, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        nameField = new ModernTextField(16, "Department name");
        descField = new ModernTextField(26, "Clinical scope & services");
        feeField = new ModernTextField("500.00", 8);
        activeCheck = new JCheckBox("Active", true);
        activeCheck.setOpaque(false);

        g.gridy = 0; g.gridx = 0; form.add(lbl("Name *"), g);
        g.gridx = 1; g.weightx = 1; form.add(nameField, g);
        g.gridx = 2; g.weightx = 0; form.add(lbl("Default Fee (INR) *"), g);
        g.gridx = 3; g.weightx = 1; form.add(feeField, g);

        g.gridy = 1; g.gridx = 0; g.weightx = 0; form.add(lbl("Description"), g);
        g.gridx = 1; g.gridwidth = 2; g.weightx = 1; form.add(descField, g);
        g.gridx = 3; g.gridwidth = 1; form.add(activeCheck, g);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        btns.setOpaque(false);
        ModernButton addBtn = new ModernButton("Add Department", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton updBtn = new ModernButton("Update Selected", ModernButton.Variant.WARNING);
        ModernButton clearBtn = new ModernButton("Clear", ModernButton.Variant.GHOST);
        addBtn.addActionListener(e -> addDept());
        updBtn.addActionListener(e -> updateDept());
        clearBtn.addActionListener(e -> { selectedId = null; nameField.setText(""); descField.setText(""); table.getTable().clearSelection(); });
        btns.add(addBtn); btns.add(updBtn); btns.add(clearBtn);
        g.gridy = 2; g.gridx = 0; g.gridwidth = 4;
        form.add(btns, g);

        table = new ModernTable(new String[]{"ID", "Department", "Description", "Default Fee", "Active"}, 25,
                "No departments found", "Add a department above.");
        table.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getTable().getSelectedRow() >= 0) {
                int r = table.getSelectedModelRow();
                if (r >= 0) {
                    selectedId = (Integer) table.getModel().getValueAt(r, 0);
                    nameField.setText((String) table.getModel().getValueAt(r, 1));
                    descField.setText((String) table.getModel().getValueAt(r, 2));
                    feeField.setText(String.valueOf(table.getModel().getValueAt(r, 3)));
                    activeCheck.setSelected((Boolean) table.getModel().getValueAt(r, 4));
                }
            }
        });

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(form, BorderLayout.NORTH);
        center.add(table, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    private JLabel lbl(String t) {
        JLabel l = new JLabel(t);
        l.setFont(DesignTokens.FONT_BODY_BOLD);
        l.setForeground(DesignTokens.textSecondary());
        return l;
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(() -> departmentDao.findAll(false), list -> {
            List<Object[]> rows = new ArrayList<>();
            for (Department d : list) {
                rows.add(new Object[]{d.getDepartmentId(), d.getName(), d.getDescription(), d.getDefaultFee(), d.isActive()});
            }
            table.setRows(rows);
        });
    }

    private void addDept() {
        if (nameField.getText().trim().isEmpty()) return;
        Department d = new Department(0, nameField.getText().trim(), descField.getText().trim(),
                new BigDecimal(feeField.getText().trim()), activeCheck.isSelected());
        runAsync(() -> departmentDao.save(d), saved -> {
            selectedId = null;
            nameField.setText("");
            descField.setText("");
            refreshData();
        });
    }

    private void updateDept() {
        if (selectedId == null) return;
        Department d = new Department(selectedId, nameField.getText().trim(), descField.getText().trim(),
                new BigDecimal(feeField.getText().trim()), activeCheck.isSelected());
        runAsync(() -> { departmentDao.update(d); return null; }, v -> refreshData());
    }
}
