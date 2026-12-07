package hospital.ui.components;

import hospital.dao.DoctorDao;
import hospital.model.Doctor;
import hospital.model.Notification;
import hospital.model.User;
import hospital.model.enums.RoleType;
import hospital.ui.ThemeManager;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Enterprise top navigation bar with sidebar toggle, logo, breadcrumbs, global search,
 * notification drawer popover, theme switcher, and user profile/logout menu.
 */
public class TopNavigationBar extends JPanel {
    private final JLabel brandLabel;
    private final JLabel breadcrumbLabel;
    private final SearchField globalSearchField;
    private final JLabel clockLabel;
    private final ModernButton notifBtn;
    private final ModernButton themeBtn;
    private final ModernButton profileBtn;
    private final ModernButton collapseBtn;

    public TopNavigationBar(User user,
                            Runnable onToggleSidebar,
                            Consumer<String> onGlobalSearch,
                            Runnable onOpenNotificationsPage,
                            Consumer<NotificationPanel> onLoadNotifications,
                            Runnable onOpenSettings,
                            Runnable onLogout) {
        setLayout(new BorderLayout(14, 0));
        setBackground(DesignTokens.bgSidebar());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, DesignTokens.border()),
                new EmptyBorder(10, 16, 10, 16)));

        // Left: Collapse + Brand + Breadcrumb
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);

        collapseBtn = new ModernButton("", ModernButton.Variant.GHOST,
                AppIcons.of(AppIcons.Type.MENU, 16, DesignTokens.textMain()));
        collapseBtn.setToolTipText("Collapse / Expand Sidebar");
        collapseBtn.setMargin(new Insets(6, 8, 6, 8));
        collapseBtn.addActionListener(e -> onToggleSidebar.run());

        JLabel logoIcon = new JLabel(AppIcons.of(AppIcons.Type.HOSPITAL, 22, DesignTokens.primary()));
        brandLabel = new JLabel("HAMS 3.0");
        brandLabel.setFont(DesignTokens.FONT_H2);
        brandLabel.setForeground(DesignTokens.textMain());

        breadcrumbLabel = new JLabel("  /  Dashboard");
        breadcrumbLabel.setFont(DesignTokens.FONT_BODY);
        breadcrumbLabel.setForeground(DesignTokens.textSecondary());

        left.add(collapseBtn);
        left.add(logoIcon);
        left.add(brandLabel);
        left.add(breadcrumbLabel);
        add(left, BorderLayout.WEST);

        // Right: Search + Clock + Notifications + Theme + Profile Menu
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);

        globalSearchField = new SearchField(18, "Global search (Ctrl+K)...");
        globalSearchField.setToolTipText("Search Patients & Appointments across HAMS");
        globalSearchField.addActionListener(e -> onGlobalSearch.accept(globalSearchField.getText().trim()));

        clockLabel = new JLabel();
        clockLabel.setFont(DesignTokens.FONT_MONO);
        clockLabel.setForeground(DesignTokens.textSecondary());

        notifBtn = new ModernButton("0", ModernButton.Variant.GHOST,
                AppIcons.of(AppIcons.Type.BELL, 16, DesignTokens.WARNING));
        notifBtn.setToolTipText("Notifications");
        notifBtn.addActionListener(e -> showNotificationPopover(onLoadNotifications, onOpenNotificationsPage));

        themeBtn = new ModernButton("", ModernButton.Variant.GHOST,
                AppIcons.of(ThemeManager.isDarkMode() ? AppIcons.Type.SUN : AppIcons.Type.MOON,
                        16, DesignTokens.secondary()));
        themeBtn.setToolTipText("Switch Dark / Light Theme");
        themeBtn.setMargin(new Insets(6, 10, 6, 10));
        themeBtn.addActionListener(e -> {
            ThemeManager.toggleTheme(this);
            updateThemeIcons();
        });

        String profileText = buildProfileLabel(user);
        profileBtn = new ModernButton(profileText, ModernButton.Variant.GHOST,
                AppIcons.of(AppIcons.Type.DOCTOR, 15, DesignTokens.primary()));
        profileBtn.addActionListener(e -> showProfileMenu(onOpenSettings, onLogout));

        right.add(globalSearchField);
        right.add(clockLabel);
        right.add(notifBtn);
        right.add(themeBtn);
        right.add(profileBtn);
        add(right, BorderLayout.EAST);
    }

    private String buildProfileLabel(User user) {
        if (user == null) return "Guest";
        String deptSuffix = "";
        if (user.getRole() == RoleType.DOCTOR) {
            Doctor doc = new DoctorDao().findByUserId(user.getUserId());
            if (doc != null && doc.getDepartmentName() != null) {
                deptSuffix = " • " + doc.getDepartmentName();
            }
        }
        return user.getFullName() + " (" + user.getRole().getDisplayName() + deptSuffix + ")";
    }

    private void showNotificationPopover(Consumer<NotificationPanel> onLoad, Runnable onViewAll) {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(BorderFactory.createLineBorder(DesignTokens.border(), 1));

        JPanel wrapper = new JPanel(new BorderLayout(0, 6));
        wrapper.setPreferredSize(new Dimension(380, 340));
        wrapper.setBackground(DesignTokens.bgCard());
        wrapper.setBorder(new EmptyBorder(8, 8, 8, 8));

        NotificationPanel np = new NotificationPanel("Recent Alerts", null);
        np.setNotifications(List.of());
        ModernButton viewAllBtn = new ModernButton("Open Notification Center", ModernButton.Variant.PRIMARY);
        viewAllBtn.addActionListener(ev -> {
            popup.setVisible(false);
            onViewAll.run();
        });

        wrapper.add(np, BorderLayout.CENTER);
        wrapper.add(viewAllBtn, BorderLayout.SOUTH);
        popup.add(wrapper);
        popup.show(notifBtn, -320, notifBtn.getHeight() + 4);
        onLoad.accept(np);
    }

    private void showProfileMenu(Runnable onOpenSettings, Runnable onLogout) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem settingsItem = new JMenuItem("Account & Settings");
        settingsItem.addActionListener(e -> onOpenSettings.run());
        JMenuItem logoutItem = new JMenuItem("Logout");
        logoutItem.addActionListener(e -> onLogout.run());
        menu.add(settingsItem);
        menu.addSeparator();
        menu.add(logoutItem);
        menu.show(profileBtn, 0, profileBtn.getHeight() + 4);
    }

    public void setBreadcrumb(String moduleName) {
        breadcrumbLabel.setText("  /  " + moduleName);
    }

    public void setClockText(String text) {
        clockLabel.setText(text);
    }

    public void setUnreadCount(int count) {
        notifBtn.setText(String.valueOf(count));
    }

    public void focusGlobalSearch() {
        globalSearchField.requestFocusInWindow();
        globalSearchField.selectAll();
    }

    public void updateThemeIcons() {
        themeBtn.setIcon(AppIcons.of(ThemeManager.isDarkMode() ? AppIcons.Type.SUN : AppIcons.Type.MOON,
                16, DesignTokens.secondary()));
        collapseBtn.setIcon(AppIcons.of(AppIcons.Type.MENU, 16, DesignTokens.textMain()));
        repaint();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(DesignTokens.bgSidebar());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, DesignTokens.border()),
                new EmptyBorder(10, 16, 10, 16)));
        if (brandLabel != null) brandLabel.setForeground(DesignTokens.textMain());
        if (breadcrumbLabel != null) breadcrumbLabel.setForeground(DesignTokens.textSecondary());
        if (clockLabel != null) clockLabel.setForeground(DesignTokens.textSecondary());
    }
}
