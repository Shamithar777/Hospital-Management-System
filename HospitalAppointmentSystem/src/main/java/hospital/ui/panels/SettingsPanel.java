package hospital.ui.panels;

import hospital.dao.SettingsDao;
import hospital.db.DataSeeder;
import hospital.db.DatabaseManager;
import hospital.model.enums.RoleType;
import hospital.security.SessionManager;
import hospital.service.AuthService;
import hospital.service.BackupService;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.Map;

/**
 * HAMS 3.0 System Settings, Database Health, Password Change, and Backup/Restore module.
 */
public class SettingsPanel extends BasePanel {
    private final SettingsDao settingsDao = new SettingsDao();
    private final BackupService backupService = new BackupService();
    private final AuthService authService = new AuthService();

    private ModernTextField nameF, addrF, phoneF, currF, taxF, durF;
    private StatCard dbHealthCard, backupCard, versionCard;

    public SettingsPanel() {
        PageHeader header = new PageHeader(
                "System Settings, Health & Backup",
                "Configure hospital profile, change password, export backups, and inspect system status");
        add(header, BorderLayout.NORTH);

        ModernCard form = new ModernCard(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 8, 6, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        nameF = new ModernTextField(22, "Hospital name");
        addrF = new ModernTextField(22, "Address");
        phoneF = new ModernTextField(16, "Contact phone");
        currF = new ModernTextField(8, "Currency");
        taxF = new ModernTextField(8, "Tax %");
        durF = new ModernTextField(8, "Duration (mins)");

        addRow(form, g, 0, "Hospital Name", nameF, "Phone", phoneF);
        addRow(form, g, 1, "Address", addrF, "Currency", currF);
        addRow(form, g, 2, "Tax Rate (%)", taxF, "Default Appt Duration (mins)", durF);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        actions.setOpaque(false);
        ModernButton saveBtn = new ModernButton("Save Settings", ModernButton.Variant.SUCCESS);
        ModernButton pwdBtn = new ModernButton("Change My Password", ModernButton.Variant.SECONDARY);
        ModernButton backupBtn = new ModernButton("Export Backup", ModernButton.Variant.PRIMARY);
        ModernButton validateBtn = new ModernButton("Validate Backup File", ModernButton.Variant.WARNING);
        ModernButton resetBtn = new ModernButton("Reset Demo Database", ModernButton.Variant.DANGER);

        saveBtn.addActionListener(e -> saveSettings());
        pwdBtn.addActionListener(e -> changePasswordDialog());
        backupBtn.addActionListener(e -> exportBackup());
        validateBtn.addActionListener(e -> validateBackup());
        resetBtn.addActionListener(e -> resetDemoDatabase());
        resetBtn.setVisible(SessionManager.hasRole(RoleType.SUPER_ADMIN));

        actions.add(saveBtn);
        actions.add(pwdBtn);
        actions.add(backupBtn);
        actions.add(validateBtn);
        actions.add(resetBtn);

        g.gridy = 3; g.gridx = 0; g.gridwidth = 4;
        form.add(actions, g);

        JPanel healthGrid = new JPanel(new GridLayout(1, 3, 12, 0));
        healthGrid.setOpaque(false);
        dbHealthCard = new StatCard("Database Status", AppIcons.Type.SHIELD, DesignTokens.SUCCESS);
        backupCard = new StatCard("Last Backup", AppIcons.Type.CLOCK, DesignTokens.secondary());
        versionCard = new StatCard("Application Version", AppIcons.Type.HOSPITAL, DesignTokens.primary());
        versionCard.setMetric("HAMS 3.0", "Java " + System.getProperty("java.version"));
        healthGrid.add(dbHealthCard);
        healthGrid.add(backupCard);
        healthGrid.add(versionCard);

        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);
        center.add(form, BorderLayout.NORTH);
        center.add(healthGrid, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        runAsync(() -> {
            Map<String, String> map = settingsDao.getAll();
            boolean healthy = DatabaseManager.getInstance().isHealthy();
            return new Object[]{map, healthy};
        }, res -> {
            @SuppressWarnings("unchecked")
            Map<String, String> map = (Map<String, String>) res[0];
            boolean healthy = (Boolean) res[1];
            nameF.setText(map.getOrDefault("hospital.name", "HAMS Multi-Specialty Hospital"));
            addrF.setText(map.getOrDefault("hospital.address", ""));
            phoneF.setText(map.getOrDefault("hospital.phone", ""));
            currF.setText(map.getOrDefault("hospital.currency", "INR"));
            taxF.setText(map.getOrDefault("hospital.tax_rate", "5.00"));
            durF.setText(map.getOrDefault("appointment.default_duration", "30"));

            dbHealthCard.setMetric(healthy ? "HEALTHY" : "OFFLINE", DatabaseManager.getInstance().getEngineLabel());
            backupCard.setMetric(map.getOrDefault("system.last_backup", "Never"), "Local SQL");
        });
    }

    private void saveSettings() {
        runAsync(() -> {
            settingsDao.set("hospital.name", nameF.getText().trim());
            settingsDao.set("hospital.address", addrF.getText().trim());
            settingsDao.set("hospital.phone", phoneF.getText().trim());
            settingsDao.set("hospital.currency", currF.getText().trim());
            settingsDao.set("hospital.tax_rate", taxF.getText().trim());
            settingsDao.set("appointment.default_duration", durF.getText().trim());
            return null;
        }, v -> JOptionPane.showMessageDialog(this, "Settings saved."));
    }

    private void changePasswordDialog() {
        JPasswordField curF = new JPasswordField(16);
        JPasswordField newF = new JPasswordField(16);
        JPanel p = new JPanel(new GridLayout(2, 2, 8, 8));
        p.add(new JLabel("Current Password:")); p.add(curF);
        p.add(new JLabel("New Password (6+ chars):")); p.add(newF);
        if (new ModernDialog(this, "Change Password", p, "Update", "Cancel").showDialog()) {
            runAsync(() -> authService.changePassword(
                    SessionManager.getCurrentUserId(),
                    new String(curF.getPassword()),
                    new String(newF.getPassword())), ok -> {
                if (ok) JOptionPane.showMessageDialog(this, "Password changed successfully.");
                else JOptionPane.showMessageDialog(this, "Current password is incorrect.", "Error", JOptionPane.ERROR_MESSAGE);
            });
        }
    }

    private void exportBackup() {
        runAsync(() -> {
            try {
                return backupService.exportBackup(new File("backups"));
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, f -> {
            JOptionPane.showMessageDialog(this, "Backup saved to: " + f.getAbsolutePath());
            refreshData();
        });
    }

    private void validateBackup() {
        JFileChooser fc = new JFileChooser(new File("backups"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        runAsync(() -> {
            try {
                return backupService.validateBackupFile(file);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, summary -> {
            JTextArea ta = new JTextArea(String.join("\n", summary), 12, 48);
            ta.setEditable(false);
            ta.setFont(DesignTokens.FONT_MONO);
            JOptionPane.showMessageDialog(this, new JScrollPane(ta), "Backup Validation Passed", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void resetDemoDatabase() {
        int ok = JOptionPane.showConfirmDialog(this,
                "Reset the entire demonstration database back to initial seed data?\n"
                + "All runtime changes will be replaced and appointments.txt will be re-migrated.",
                "Confirm Demo Database Reset", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        runAsync(() -> { new DataSeeder().resetDemoDatabase(); return null; },
                v -> { JOptionPane.showMessageDialog(this, "Demo database reset complete."); refreshData(); });
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, String l1, JComponent c1, String l2, JComponent c2) {
        g.gridy = row;
        JLabel lbl1 = new JLabel(l1); lbl1.setFont(DesignTokens.FONT_BODY_BOLD); lbl1.setForeground(DesignTokens.textSecondary());
        JLabel lbl2 = new JLabel(l2); lbl2.setFont(DesignTokens.FONT_BODY_BOLD); lbl2.setForeground(DesignTokens.textSecondary());
        g.gridx = 0; g.weightx = 0; p.add(lbl1, g);
        g.gridx = 1; g.weightx = 1; p.add(c1, g);
        g.gridx = 2; g.weightx = 0; p.add(lbl2, g);
        g.gridx = 3; g.weightx = 1; p.add(c2, g);
    }
}
