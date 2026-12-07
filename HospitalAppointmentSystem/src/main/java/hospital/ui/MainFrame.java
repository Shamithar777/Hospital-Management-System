package hospital.ui;

import hospital.dao.AppointmentDao;
import hospital.dao.PatientDao;
import hospital.model.Appointment;
import hospital.model.Notification;
import hospital.model.Patient;
import hospital.model.User;
import hospital.model.enums.RoleType;
import hospital.security.SessionManager;
import hospital.service.AuthService;
import hospital.service.NotificationServiceImpl;
import hospital.ui.components.NotificationPanel;
import hospital.ui.components.SidebarNavigation;
import hospital.ui.components.TopNavigationBar;
import hospital.ui.panels.*;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Centralized HAMS 3.0 application shell featuring TopNavigationBar,
 * collapsible SidebarNavigation, CardLayout workspace, async global search,
 * and clean SwingWorker / Timer lifecycle management.
 */
public class MainFrame extends JFrame {
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm:ss");

    private final AuthService authService = new AuthService();
    private final NotificationServiceImpl notificationService = new NotificationServiceImpl();

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentArea = new JPanel(cardLayout);
    private final Map<String, BasePanel> panels = new LinkedHashMap<>();

    private final TopNavigationBar topBar;
    private final SidebarNavigation sidebar;
    private final Timer clockTimer;
    private final Timer notifTimer;
    private String currentModule = "Dashboard";

    public MainFrame() {
        User user = SessionManager.getCurrentUser();
        setTitle("HAMS 3.0 – Intelligent Hospital Management System");
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1440, screen.width - 40), Math.min(900, screen.height - 60));
        setMinimumSize(new Dimension(1080, 680));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(DesignTokens.bgMain());

        setLayout(new BorderLayout());
        contentArea.setBackground(DesignTokens.bgMain());

        sidebar = new SidebarNavigation(user, this::navigateTo, this::performLogout);
        topBar = new TopNavigationBar(
                user,
                sidebar::toggleCollapsed,
                this::runGlobalSearchAsync,
                () -> navigateTo("Notifications"),
                this::loadPopoverNotificationsAsync,
                () -> navigateTo("Settings"),
                this::performLogout
        );

        add(topBar, BorderLayout.NORTH);
        add(sidebar, BorderLayout.WEST);
        add(contentArea, BorderLayout.CENTER);

        registerModules();

        String landing = "Dashboard";
        if (user != null) {
            if (user.getRole() == RoleType.DOCTOR) landing = "Queue Management";
            else if (user.getRole() == RoleType.PATIENT) landing = "Appointments";
        }
        navigateTo(landing);

        // Keyboard shortcuts: Ctrl+K -> Global Search, F5 -> Refresh active panel
        getRootPane().registerKeyboardAction(
                e -> topBar.focusGlobalSearch(),
                KeyStroke.getKeyStroke(KeyEvent.VK_K, KeyEvent.CTRL_DOWN_MASK),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(
                e -> {
                    BasePanel active = panels.get(currentModule);
                    if (active != null) active.refreshData();
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        clockTimer = new Timer(1000, e -> topBar.setClockText(LocalDateTime.now().format(CLOCK_FMT)));
        clockTimer.start();
        topBar.setClockText(LocalDateTime.now().format(CLOCK_FMT));

        notifTimer = new Timer(15000, e -> refreshNotificationCountAsync());
        notifTimer.start();
        refreshNotificationCountAsync();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stopTimers();
            }
        });
    }

    private void registerModules() {
        DashboardPanel dashboard = new DashboardPanel();
        dashboard.setOnNotificationsUpdated(this::refreshNotificationCountAsync);
        register("Dashboard", dashboard);
        register("Appointments", new AppointmentsPanel());
        register("Patients", new PatientsPanel());
        register("Doctors", new DoctorsPanel());
        register("Departments", new DepartmentsPanel());
        register("Queue Management", new QueuePanel());
        register("Medical Records", new MedicalRecordsPanel());
        register("Prescriptions", new PrescriptionsPanel());
        register("Billing", new BillingPanel());
        register("Smart Analytics", new AnalyticsPanel());
        register("Reports", new ReportsPanel());
        register("Notifications", new NotificationsPanel());
        register("Staff Management", new StaffPanel());
        register("Audit Logs", new AuditLogsPanel());
        register("Settings", new SettingsPanel());
    }

    private void register(String key, BasePanel panel) {
        panels.put(key, panel);
        contentArea.add(panel, key);
    }

    public void navigateTo(String key) {
        BasePanel panel = panels.get(key);
        if (panel != null) {
            currentModule = key;
            cardLayout.show(contentArea, key);
            sidebar.setActiveKey(key);
            topBar.setBreadcrumb(key);
            panel.refreshData();
        }
    }

    private void runGlobalSearchAsync(String query) {
        if (query == null || query.isEmpty()) return;
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                List<Patient> pats = new PatientDao().search(query);
                List<Appointment> appts = new AppointmentDao().search(query);
                StringBuilder sb = new StringBuilder();
                sb.append("Patients matching \"").append(query).append("\" (").append(pats.size()).append("):\n");
                for (int i = 0; i < Math.min(10, pats.size()); i++) {
                    Patient p = pats.get(i);
                    sb.append("  • ").append(p.getCode()).append(" - ").append(p.getFullName())
                      .append(" (").append(p.getPhone()).append(")\n");
                }
                sb.append("\nAppointments matching \"").append(query).append("\" (").append(appts.size()).append("):\n");
                for (int i = 0; i < Math.min(10, appts.size()); i++) {
                    sb.append("  • ").append(appts.get(i)).append("\n");
                }
                return sb.toString();
            }

            @Override
            protected void done() {
                try {
                    JTextArea ta = new JTextArea(get(), 15, 64);
                    ta.setEditable(false);
                    ta.setFont(DesignTokens.FONT_MONO);
                    JOptionPane.showMessageDialog(MainFrame.this, new JScrollPane(ta),
                            "Global Search Results", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainFrame.this, ex.getMessage(),
                            "Search Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void loadPopoverNotificationsAsync(NotificationPanel np) {
        new SwingWorker<List<Notification>, Void>() {
            @Override
            protected List<Notification> doInBackground() {
                return notificationService.getNotificationsForUser(SessionManager.getCurrentUserId(), false);
            }

            @Override
            protected void done() {
                try {
                    List<Notification> list = get();
                    np.setNotifications(list.size() > 8 ? list.subList(0, 8) : list);
                } catch (Exception ignored) {}
            }
        }.execute();
    }

    private void refreshNotificationCountAsync() {
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                return notificationService.getUnreadCount(SessionManager.getCurrentUserId());
            }

            @Override
            protected void done() {
                try {
                    topBar.setUnreadCount(get());
                } catch (Exception ignored) {}
            }
        }.execute();
    }

    private void stopTimers() {
        if (clockTimer != null) clockTimer.stop();
        if (notifTimer != null) notifTimer.stop();
    }

    private void performLogout() {
        stopTimers();
        authService.logout();
        dispose();
        new LoginFrame().setVisible(true);
    }
}
