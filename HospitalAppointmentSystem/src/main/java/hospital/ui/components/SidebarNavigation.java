package hospital.ui.components;

import hospital.model.User;
import hospital.model.enums.RoleType;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Collapsible enterprise sidebar navigation with module grouping, Lucide-style vector icons,
 * tooltips, active indicator highlight, and role-based item visibility.
 */
public class SidebarNavigation extends JPanel {
    private static final int WIDTH_EXPANDED = 232;
    private static final int WIDTH_COLLAPSED = 68;

    private final JPanel itemsPanel = new JPanel();
    private final JPanel bottomPanel = new JPanel(new BorderLayout());
    private final Map<String, NavItemButton> itemButtons = new LinkedHashMap<>();
    private final List<JLabel> groupHeaders = new ArrayList<>();
    private final ModernButton logoutBtn;
    private final Consumer<String> onNavigate;

    private boolean collapsed = false;
    private String activeKey = "Dashboard";

    public SidebarNavigation(User user, Consumer<String> onNavigate, Runnable onLogout) {
        this.onNavigate = onNavigate;
        setLayout(new BorderLayout());
        setBackground(DesignTokens.bgSidebar());
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, DesignTokens.border()));
        setPreferredSize(new Dimension(WIDTH_EXPANDED, 0));

        itemsPanel.setLayout(new BoxLayout(itemsPanel, BoxLayout.Y_AXIS));
        itemsPanel.setOpaque(false);
        itemsPanel.setBorder(new EmptyBorder(6, 10, 6, 10));

        buildMenuItems(user != null ? user.getRole() : RoleType.PATIENT);

        JScrollPane scroll = new JScrollPane(itemsPanel);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getHorizontalScrollBarPolicy();
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        logoutBtn = new ModernButton("Logout", ModernButton.Variant.DANGER,
                AppIcons.of(AppIcons.Type.LOGOUT, 16, Color.WHITE));
        logoutBtn.setToolTipText("Sign out of HAMS 3.0");
        logoutBtn.addActionListener(e -> onLogout.run());

        bottomPanel.setOpaque(false);
        bottomPanel.setBorder(new EmptyBorder(10, 10, 12, 10));
        bottomPanel.add(logoutBtn, BorderLayout.CENTER);

        add(scroll, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void buildMenuItems(RoleType role) {
        boolean isAdmin = role == RoleType.SUPER_ADMIN || role == RoleType.ADMIN;
        boolean notPatient = role != RoleType.PATIENT;
        boolean notReception = role != RoleType.RECEPTIONIST;
        boolean notDoctor = role != RoleType.DOCTOR;

        addGroup("OVERVIEW", notPatient || isAdmin);
        if (notPatient) addItem("Dashboard", AppIcons.Type.DASHBOARD, "Hospital overview & KPIs");
        if (isAdmin) addItem("Smart Analytics", AppIcons.Type.ANALYTICS, "Demand forecast & workload analytics");
        if (isAdmin) addItem("Reports", AppIcons.Type.REPORTS, "Generate & export PDF / Excel / CSV reports");

        addGroup("CLINICAL & OPS", true);
        addItem("Appointments", AppIcons.Type.CALENDAR, "Book, reschedule, cancel & QR confirmation");
        if (notPatient) addItem("Queue Management", AppIcons.Type.QUEUE, "Live patient tokens & waiting board");
        if (notPatient) addItem("Patients", AppIcons.Type.PATIENTS, "Patient directory & registration");
        if (notPatient) addItem("Doctors", AppIcons.Type.DOCTOR, "Doctors, schedules & leave management");
        if (isAdmin) addItem("Departments", AppIcons.Type.DEPARTMENT, "Clinical departments & default fees");
        if (notReception) addItem("Medical Records", AppIcons.Type.RECORDS, "Patient medical profiles & consultations");
        if (notReception) addItem("Prescriptions", AppIcons.Type.PRESCRIPTION, "Prescriptions & PDF export");

        addGroup("FINANCE & ADMIN", true);
        if (notDoctor) addItem("Billing", AppIcons.Type.BILLING, "Invoices, simulated payments & receipts");
        addItem("Notifications", AppIcons.Type.BELL, "Alerts & appointment reminders");
        if (isAdmin) addItem("Staff Management", AppIcons.Type.STAFF, "Manage staff & user accounts");
        if (isAdmin) addItem("Audit Logs", AppIcons.Type.SHIELD, "Security & compliance audit log");
        addItem("Settings", AppIcons.Type.SETTINGS, "System settings, password & backups");
    }

    private void addGroup(String label, boolean visible) {
        if (!visible) return;
        JLabel hdr = new JLabel(label);
        hdr.setFont(DesignTokens.FONT_CAPTION_BOLD);
        hdr.setForeground(DesignTokens.textSecondary());
        hdr.setBorder(new EmptyBorder(6, 8, 2, 8));
        hdr.setAlignmentX(Component.LEFT_ALIGNMENT);
        groupHeaders.add(hdr);
        itemsPanel.add(hdr);
    }

    private void addItem(String key, AppIcons.Type iconType, String tooltip) {
        NavItemButton btn = new NavItemButton(key, iconType, tooltip);
        btn.addActionListener(e -> {
            setActiveKey(key);
            onNavigate.accept(key);
        });
        itemButtons.put(key, btn);
        itemsPanel.add(btn);
        itemsPanel.add(Box.createVerticalStrut(2));
    }

    public void setActiveKey(String key) {
        this.activeKey = key;
        itemButtons.forEach((k, b) -> b.setActive(k.equals(key)));
        repaint();
    }

    public void toggleCollapsed() {
        collapsed = !collapsed;
        setPreferredSize(new Dimension(collapsed ? WIDTH_COLLAPSED : WIDTH_EXPANDED, 0));
        for (JLabel hdr : groupHeaders) {
            hdr.setVisible(!collapsed);
        }
        itemButtons.values().forEach(b -> b.setCollapsed(collapsed));
        logoutBtn.setText(collapsed ? "" : "Logout");
        revalidate();
        repaint();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(DesignTokens.bgSidebar());
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, DesignTokens.border()));
        if (groupHeaders != null) {
            for (JLabel h : groupHeaders) h.setForeground(DesignTokens.textSecondary());
        }
        if (itemButtons != null) {
            itemButtons.values().forEach(NavItemButton::refreshTheme);
        }
    }

    private static class NavItemButton extends JButton {
        private final String labelText;
        private final AppIcons.Type iconType;
        private boolean active;
        private boolean collapsed;

        NavItemButton(String labelText, AppIcons.Type iconType, String tooltip) {
            this.labelText = labelText;
            this.iconType = iconType;
            setText(labelText);
            setToolTipText(tooltip);
            setHorizontalAlignment(SwingConstants.LEFT);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            setPreferredSize(new Dimension(208, 30));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setIconTextGap(10);
            setFont(DesignTokens.FONT_BODY);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(4, 12, 4, 10));
            refreshTheme();
        }

        void setActive(boolean active) {
            this.active = active;
            setFont(active ? DesignTokens.FONT_BODY_BOLD : DesignTokens.FONT_BODY);
            refreshTheme();
        }

        void setCollapsed(boolean collapsed) {
            this.collapsed = collapsed;
            setText(collapsed ? "" : labelText);
            setHorizontalAlignment(collapsed ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(new EmptyBorder(6, collapsed ? 6 : 12, 6, collapsed ? 6 : 10));
        }

        void refreshTheme() {
            Color fg = active ? DesignTokens.primary() : DesignTokens.textSecondary();
            setForeground(active ? DesignTokens.textMain() : DesignTokens.textSecondary());
            setIcon(AppIcons.of(iconType, 17, fg));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active) {
                g2.setColor(DesignTokens.softTint(DesignTokens.primary(), 35));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(DesignTokens.primary());
                g2.fillRoundRect(0, 6, 3, getHeight() - 12, 3, 3);
            } else if (getModel().isRollover()) {
                g2.setColor(DesignTokens.softTint(DesignTokens.textSecondary(), 22));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
