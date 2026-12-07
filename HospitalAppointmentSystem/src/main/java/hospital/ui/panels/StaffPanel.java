package hospital.ui.panels;

import hospital.dao.AuditLogDao;
import hospital.dao.UserDao;
import hospital.model.User;
import hospital.model.enums.RoleType;
import hospital.security.PasswordHasher;
import hospital.security.SessionManager;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Staff & User Account Management module.
 */
public class StaffPanel extends BasePanel {
    private final UserDao userDao = new UserDao();
    private final AuditLogDao auditDao = new AuditLogDao();

    private ModernTable table;

    public StaffPanel() {
        PageHeader header = new PageHeader(
                "Staff & User Account Management",
                "Create role-based accounts and manage active status");

        ModernButton addBtn = new ModernButton("Create User", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton toggleBtn = new ModernButton("Activate / Deactivate", ModernButton.Variant.WARNING);
        addBtn.addActionListener(e -> createUserDialog());
        toggleBtn.addActionListener(e -> toggleActive());
        header.addAction(addBtn);
        header.addAction(toggleBtn);
        add(header, BorderLayout.NORTH);

        table = new ModernTable(new String[]{"ID", "Username", "Full Name", "Role", "Email", "Phone", "Active", "Last Login"},
                25, "No user accounts", "Create a user account above.");
        add(table, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(userDao::findAll, list -> {
            List<Object[]> rows = new ArrayList<>();
            for (User u : list) {
                rows.add(new Object[]{
                        u.getUserId(), u.getUsername(), u.getFullName(), u.getRole(),
                        u.getEmail(), u.getPhone(), u.isActive(), u.getLastLogin()
                });
            }
            table.setRows(rows);
        });
    }

    private void createUserDialog() {
        ModernTextField userF = new ModernTextField(16, "Username");
        JPasswordField passF = new JPasswordField(16);
        ModernTextField nameF = new ModernTextField(16, "Full name");
        ModernTextField emailF = new ModernTextField(16, "Email");
        ModernTextField phoneF = new ModernTextField(14, "Phone");
        ModernComboBox<RoleType> roleBox = new ModernComboBox<>(RoleType.values());

        JPanel p = new JPanel(new GridLayout(6, 2, 8, 8));
        p.add(new JLabel("Username:")); p.add(userF);
        p.add(new JLabel("Password:")); p.add(passF);
        p.add(new JLabel("Full Name:")); p.add(nameF);
        p.add(new JLabel("Email:")); p.add(emailF);
        p.add(new JLabel("Phone:")); p.add(phoneF);
        p.add(new JLabel("Role:")); p.add(roleBox);

        if (new ModernDialog(this, "Create User Account", p, "Create", "Cancel").showDialog()) {
            String pass = new String(passF.getPassword());
            if (userF.getText().trim().isEmpty() || pass.length() < 6) {
                JOptionPane.showMessageDialog(this, "Username required and password must be at least 6 chars.");
                return;
            }
            User u = new User();
            u.setUsername(userF.getText().trim());
            u.setPasswordHash(PasswordHasher.hash(pass));
            u.setFullName(nameF.getText().trim());
            u.setEmail(emailF.getText().trim());
            u.setPhone(phoneF.getText().trim());
            u.setActive(true);
            RoleType role = (RoleType) roleBox.getSelectedItem();

            runAsync(() -> {
                User created = userDao.createUser(u, role);
                auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                        "CREATE_USER", "USER", created.getUsername(), "Created " + role + " account");
                return created;
            }, created -> refreshData());
        }
    }

    private void toggleActive() {
        int row = table.getSelectedModelRow();
        if (row < 0) return;
        int uid = (Integer) table.getModel().getValueAt(row, 0);
        boolean active = (Boolean) table.getModel().getValueAt(row, 6);
        runAsync(() -> {
            userDao.setActive(uid, !active);
            auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                    "TOGGLE_USER_ACTIVE", "USER", String.valueOf(uid), "Set active=" + (!active));
            return null;
        }, v -> refreshData());
    }
}
