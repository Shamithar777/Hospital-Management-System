package hospital.ui.panels;

import hospital.dao.AppointmentDao;
import hospital.dao.QueueDao;
import hospital.model.Appointment;
import hospital.model.Notification;
import hospital.model.QueueToken;
import hospital.security.SessionManager;
import hospital.service.AnalyticsService;
import hospital.service.NotificationServiceImpl;
import hospital.ui.ThemeManager;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.ChartStyler;
import hospital.ui.theme.DesignTokens;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * HAMS 3.0 Enterprise Dashboard: crisp unstretched 260px+ tall charts,
 * full-width readable tables with zero truncated Status columns, and clean notification feed.
 */
public class DashboardPanel extends BasePanel {
    private static final DateTimeFormatter SHORT_DAY_FMT = DateTimeFormatter.ofPattern("dd MMM");

    private final AnalyticsService analytics = new AnalyticsService();
    private final AppointmentDao appointmentDao = new AppointmentDao();
    private final QueueDao queueDao = new QueueDao();
    private final NotificationServiceImpl notificationService = new NotificationServiceImpl();

    private final ModernComboBox<String> rangeCombo;
    private final StatCard[] kpiCards = new StatCard[10];
    private final JPanel chartsGrid = new JPanel(new GridLayout(2, 3, 12, 12));
    private final ModernTable recentTable;
    private final ModernTable queueTable;
    private final NotificationPanel notificationsCard;
    private Runnable onNotificationsUpdated;

    public DashboardPanel() {
        PageHeader header = new PageHeader(
                "Hospital Overview Dashboard",
                "Real-time operational KPIs, clinical trends, revenue, and live queue status");

        rangeCombo = new ModernComboBox<>(new String[]{"All Time", "Last 30 Days", "Last 7 Days", "Today"});
        rangeCombo.addActionListener(e -> refreshData());

        ModernButton refreshBtn = new ModernButton("Refresh", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.REFRESH, 15, Color.WHITE));
        refreshBtn.addActionListener(e -> refreshData());

        header.addAction(new JLabel("Date Range:"));
        header.addAction(rangeCombo);
        header.addAction(refreshBtn);
        add(header, BorderLayout.NORTH);

        // Scrollable width-tracking workspace so charts and tables keep generous, uncramped heights
        ScrollablePanel workspace = new ScrollablePanel();
        workspace.setLayout(new GridBagLayout());
        workspace.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1.0;
        g.fill = GridBagConstraints.HORIZONTAL;

        // 1. 10 KPI Cards (2x5)
        JPanel kpiGrid = new JPanel(new GridLayout(2, 5, 10, 10));
        kpiGrid.setOpaque(false);
        kpiGrid.setPreferredSize(new Dimension(900, 168));

        kpiCards[0] = new StatCard("Total Patients", AppIcons.Type.PATIENTS, DesignTokens.INFO);
        kpiCards[1] = new StatCard("Total Doctors", AppIcons.Type.DOCTOR, DesignTokens.primary());
        kpiCards[2] = new StatCard("Available Doctors", AppIcons.Type.CHECK, DesignTokens.SUCCESS);
        kpiCards[3] = new StatCard("Departments", AppIcons.Type.DEPARTMENT, DesignTokens.PURPLE);
        kpiCards[4] = new StatCard("Total Appointments", AppIcons.Type.CALENDAR, DesignTokens.secondary());
        kpiCards[5] = new StatCard("Today's Appointments", AppIcons.Type.CLOCK, DesignTokens.WARNING);
        kpiCards[6] = new StatCard("Completed", AppIcons.Type.CHECK, DesignTokens.SUCCESS);
        kpiCards[7] = new StatCard("Cancelled", AppIcons.Type.ALERT, DesignTokens.DANGER);
        kpiCards[8] = new StatCard("Waiting Queue", AppIcons.Type.QUEUE, DesignTokens.WARNING);
        kpiCards[9] = new StatCard("Today's Revenue", AppIcons.Type.REVENUE, DesignTokens.primary());
        for (StatCard c : kpiCards) kpiGrid.add(c);

        g.gridy = 0;
        g.insets = new Insets(0, 0, 14, 0);
        workspace.add(kpiGrid, g);

        // 2. 6 JFreeChart Analytics Cards (2x3, ~275px height per chart for crisp 1:1 labels)
        chartsGrid.setOpaque(false);
        chartsGrid.setPreferredSize(new Dimension(900, 560));
        g.gridy = 1;
        g.insets = new Insets(0, 0, 14, 0);
        workspace.add(chartsGrid, g);

        // 3. Tables Row (2 columns 50/50 so all 5 columns fit cleanly with no horizontal scrollbars)
        JPanel tablesRow = new JPanel(new GridLayout(1, 2, 12, 0));
        tablesRow.setOpaque(false);
        tablesRow.setPreferredSize(new Dimension(900, 290));

        recentTable = new ModernTable(new String[]{"Code", "Patient", "Doctor", "Date", "Status"}, 12,
                "No recent appointments", "Appointments will appear here once booked.");
        recentTable.setFooterVisible(false);
        recentTable.setColumnWidths(84, 132, 134, 102, 114);

        queueTable = new ModernTable(new String[]{"Token", "Patient", "Doctor", "Priority", "Status"}, 12,
                "Queue is empty", "Checked-in patients for today appear here.");
        queueTable.setFooterVisible(false);
        queueTable.setColumnWidths(74, 134, 136, 86, 118);

        tablesRow.add(wrapTitled("Recent Appointments", recentTable));
        tablesRow.add(wrapTitled("Today's Active Queue", queueTable));

        g.gridy = 2;
        g.insets = new Insets(0, 0, 14, 0);
        workspace.add(tablesRow, g);

        // 4. Full-width Recent Notifications feed
        notificationsCard = new NotificationPanel("Recent Notifications", () -> {
            runAsync(() -> {
                notificationService.markAllAsRead(SessionManager.getCurrentUserId());
                return null;
            }, v -> {
                refreshData();
                if (onNotificationsUpdated != null) onNotificationsUpdated.run();
            });
        });
        notificationsCard.setPreferredSize(new Dimension(900, 260));

        g.gridy = 3;
        g.insets = new Insets(0, 0, 4, 0);
        workspace.add(notificationsCard, g);

        JScrollPane scroll = new JScrollPane(workspace);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);

        ThemeManager.addThemeListener(this::refreshData);
    }

    public void setOnNotificationsUpdated(Runnable onNotificationsUpdated) {
        this.onNotificationsUpdated = onNotificationsUpdated;
    }

    private JPanel wrapTitled(String title, ModernTable tbl) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(title);
        l.setFont(DesignTokens.FONT_H3);
        l.setForeground(DesignTokens.textMain());
        p.add(l, BorderLayout.NORTH);
        p.add(tbl, BorderLayout.CENTER);
        return p;
    }

    @Override
    public void refreshData() {
        String range = (String) rangeCombo.getSelectedItem();
        LocalDate to = LocalDate.now();
        LocalDate from = null;
        int trendDays = 14;
        if ("Today".equals(range)) {
            from = to;
            trendDays = 7;
        } else if ("Last 7 Days".equals(range)) {
            from = to.minusDays(6);
            trendDays = 7;
        } else if ("Last 30 Days".equals(range)) {
            from = to.minusDays(29);
            trendDays = 14;
        } else {
            to = null;
            trendDays = 14;
        }

        final LocalDate fFrom = from;
        final LocalDate fTo = to;
        final int fTrendDays = trendDays;

        runAsync(() -> {
            Payload p = new Payload();
            p.trendDays = fTrendDays;
            p.stats = analytics.getDashboardStats(fFrom, fTo);
            p.byDept = analytics.getAppointmentsByDepartment(fFrom, fTo);
            p.byStatus = analytics.getAppointmentsByStatus(fFrom, fTo);
            p.dailyAppts = analytics.getDailyTrends(fTrendDays);
            p.dailyRevenue = analytics.getDailyRevenueTrends(fTrendDays);
            p.regTrends = analytics.getPatientRegistrationTrends(fTrendDays);
            p.byDoctor = analytics.getAppointmentsByDoctor(fFrom, fTo);
            p.recent = appointmentDao.findAll();
            p.queue = queueDao.findByDate(LocalDate.now());
            p.notifications = notificationService.getNotificationsForUser(SessionManager.getCurrentUserId(), false);
            return p;
        }, p -> {
            kpiCards[0].setMetric(String.valueOf(p.stats.totalPatients), "Registered");
            kpiCards[1].setMetric(String.valueOf(p.stats.totalDoctors), "Active staff");
            kpiCards[2].setMetric(String.valueOf(p.stats.availableDoctors), "On duty");
            kpiCards[3].setMetric(String.valueOf(p.stats.totalDepartments), "Specialties");
            kpiCards[4].setMetric(String.valueOf(p.stats.totalAppointments), range);
            kpiCards[5].setMetric(String.valueOf(p.stats.todayAppointments), "Scheduled");
            kpiCards[6].setMetric(String.valueOf(p.stats.completedAppointments), "Done");
            kpiCards[7].setMetric(String.valueOf(p.stats.cancelledAppointments), "Cancelled");
            kpiCards[8].setMetric(String.valueOf(p.stats.waitingPatients),
                    String.format("~%.0fm wait", p.stats.avgWaitMins));
            kpiCards[9].setMetric("INR " + p.stats.todayRevenue, "Collected");

            rebuildCharts(p);

            List<Object[]> recentRows = new ArrayList<>();
            int lim = Math.min(12, p.recent.size());
            for (int i = 0; i < lim; i++) {
                Appointment a = p.recent.get(i);
                recentRows.add(new Object[]{
                        a.getAppointmentId(), a.getPatientName(), a.getDoctor(), a.getDate(), a.getStatus()
                });
            }
            recentTable.setRows(recentRows);

            List<Object[]> qRows = new ArrayList<>();
            for (QueueToken q : p.queue) {
                qRows.add(new Object[]{
                        q.getTokenNumber(), q.getPatientName(), q.getDoctorName(), q.getPriority(), q.getStatus()
                });
            }
            queueTable.setRows(qRows);

            notificationsCard.setNotifications(
                    p.notifications.size() > 8 ? p.notifications.subList(0, 8) : p.notifications);
        });
    }

    private void rebuildCharts(Payload p) {
        chartsGrid.removeAll();

        // 1. Appointments by Department (Top 8)
        DefaultCategoryDataset deptDs = new DefaultCategoryDataset();
        int dc = 0;
        for (Map.Entry<String, Integer> e : p.byDept.entrySet()) {
            if (dc++ >= 8) break;
            deptDs.addValue(e.getValue(), "Appointments", e.getKey());
        }
        JFreeChart deptChart = ChartFactory.createBarChart(
                "Appointments by Department", null, "Count",
                deptDs, PlotOrientation.HORIZONTAL, false, true, false);
        chartsGrid.add(wrapChartCard(deptChart));

        // 2. Status Distribution
        DefaultPieDataset<String> statusDs = new DefaultPieDataset<>();
        p.byStatus.forEach(statusDs::setValue);
        JFreeChart statusChart = ChartFactory.createPieChart(
                "Appointment Status Distribution", statusDs, true, true, false);
        chartsGrid.add(wrapChartCard(statusChart));

        // 3. Appointment Trend
        DefaultCategoryDataset trendDs = new DefaultCategoryDataset();
        p.dailyAppts.forEach((d, v) -> trendDs.addValue(v, "Bookings", formatAxisDate(d)));
        JFreeChart trendChart = ChartFactory.createLineChart(
                p.trendDays + "-Day Appointment Trend", null, "Appointments",
                trendDs, PlotOrientation.VERTICAL, false, true, false);
        chartsGrid.add(wrapChartCard(trendChart));

        // 4. Revenue Analytics
        DefaultCategoryDataset revDs = new DefaultCategoryDataset();
        p.dailyRevenue.forEach((d, v) -> revDs.addValue(v != null ? v : BigDecimal.ZERO, "Revenue", formatAxisDate(d)));
        JFreeChart revChart = ChartFactory.createBarChart(
                "Revenue Analytics (" + p.trendDays + " Days)", null, "INR",
                revDs, PlotOrientation.VERTICAL, false, true, false);
        chartsGrid.add(wrapChartCard(revChart));

        // 5. Patient Registration Trends
        DefaultCategoryDataset regDs = new DefaultCategoryDataset();
        p.regTrends.forEach((d, v) -> regDs.addValue(v, "Registrations", formatAxisDate(d)));
        JFreeChart regChart = ChartFactory.createLineChart(
                "Patient Registrations (" + p.trendDays + " Days)", null, "Patients",
                regDs, PlotOrientation.VERTICAL, false, true, false);
        chartsGrid.add(wrapChartCard(regChart));

        // 6. Doctor Workload Distribution (Top 8)
        DefaultCategoryDataset docDs = new DefaultCategoryDataset();
        int count = 0;
        for (Map.Entry<String, Integer> e : p.byDoctor.entrySet()) {
            if (count++ >= 8) break;
            docDs.addValue(e.getValue(), "Appointments", e.getKey());
        }
        JFreeChart docChart = ChartFactory.createBarChart(
                "Doctor Workload Distribution", null, "Count",
                docDs, PlotOrientation.HORIZONTAL, false, true, false);
        chartsGrid.add(wrapChartCard(docChart));

        chartsGrid.revalidate();
        chartsGrid.repaint();
    }

    private String formatAxisDate(String isoDate) {
        try {
            return LocalDate.parse(isoDate).format(SHORT_DAY_FMT);
        } catch (Exception e) {
            return isoDate;
        }
    }

    private ModernCard wrapChartCard(JFreeChart chart) {
        ModernCard card = new ModernCard(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        card.add(ChartStyler.styledPanel(chart), BorderLayout.CENTER);
        return card;
    }

    /** Tracks viewport width so GridBag children resize horizontally without horizontal scrollbars. */
    private static class ScrollablePanel extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 90; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static class Payload {
        int trendDays;
        AnalyticsService.DashboardStats stats;
        Map<String, Integer> byDept;
        Map<String, Integer> byStatus;
        Map<String, Integer> dailyAppts;
        Map<String, BigDecimal> dailyRevenue;
        Map<String, Integer> regTrends;
        Map<String, Integer> byDoctor;
        List<Appointment> recent;
        List<QueueToken> queue;
        List<Notification> notifications;
    }
}
