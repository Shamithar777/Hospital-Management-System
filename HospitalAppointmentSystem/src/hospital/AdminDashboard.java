package hospital;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

public class AdminDashboard extends JFrame {

    private final AppointmentManager manager = AppointmentManager.getInstance();

    private final Color navy = new Color(25, 45, 80);
    private final Color blue = new Color(45, 105, 180);
    private final Color background = new Color(243, 246, 251);
    private final Color green = new Color(35, 145, 90);
    private final Color purple = new Color(125, 85, 190);
    private final Color orange = new Color(220, 135, 35);

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private JLabel totalValue;
    private JLabel todayValue;
    private JLabel departmentValue;
    private JLabel doctorValue;
    private DefaultTableModel departmentModel;
    private DepartmentChart chart;
    private AppointmentForm activeForm;

    public AdminDashboard() {
        setTitle("Hospital Appointment Management System - Admin Dashboard");
        setSize(1100, 700);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(background);

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(navy);
        header.setBorder(new EmptyBorder(18, 25, 18, 25));
        JPanel titles = new JPanel(new GridLayout(2, 1));
        titles.setOpaque(false);
        JLabel title = new JLabel("ADMIN DASHBOARD");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Hospital Appointment Management System");
        sub.setForeground(new Color(200, 215, 235));
        titles.add(title);
        titles.add(sub);
        JButton logout = makeButton("Logout", new Color(60, 85, 130));
        logout.addActionListener(e -> {
            if (activeForm != null) {
                activeForm.dispose();
            }
            dispose();
            new LoginForm().setVisible(true);
        });
        header.add(titles, BorderLayout.WEST);
        header.add(logout, BorderLayout.EAST);

        // Overview cards
        JPanel body = new JPanel(new BorderLayout(0, 15));
        body.setBackground(background);
        body.setBorder(new EmptyBorder(15, 25, 15, 25));

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        JLabel overview = new JLabel("Overview");
        overview.setFont(new Font("SansSerif", Font.BOLD, 18));
        JPanel cards = new JPanel(new GridLayout(1, 4, 15, 0));
        cards.setOpaque(false);
        totalValue = new JLabel("0");
        todayValue = new JLabel("0");
        departmentValue = new JLabel("0");
        doctorValue = new JLabel("0");
        cards.add(makeCard("TOTAL APPOINTMENTS", totalValue, blue));
        cards.add(makeCard("TODAY'S APPOINTMENTS", todayValue, orange));
        cards.add(makeCard("DEPARTMENTS BOOKED", departmentValue, green));
        cards.add(makeCard("DOCTORS BOOKED", doctorValue, purple));
        top.add(overview, BorderLayout.NORTH);
        top.add(cards, BorderLayout.CENTER);

        // Chart and table
        JPanel middle = new JPanel(new GridLayout(1, 2, 15, 0));
        middle.setOpaque(false);
        chart = new DepartmentChart();
        JScrollPane chartScroll = new JScrollPane(chart);
        chartScroll.setBorder(null);
        chartScroll.getVerticalScrollBar().setUnitIncrement(12);
        JPanel chartPanel = wrap("Department Analytics", chartScroll);

        departmentModel = new DefaultTableModel(
                new String[]{"Department", "Number of Appointments"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(departmentModel);
        table.setRowHeight(24);
        JPanel tablePanel = wrap("Department-wise Appointment Count", new JScrollPane(table));
        middle.add(chartPanel);
        middle.add(tablePanel);

        // Buttons
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setOpaque(false);
        JButton refresh = makeButton("Refresh Dashboard (F5)", green);
        JButton manage = makeButton("Manage Appointments", blue);
        refresh.addActionListener(e -> refreshDashboard());
        manage.addActionListener(e -> openAppointmentForm());
        buttons.add(refresh);
        buttons.add(manage);

        body.add(top, BorderLayout.NORTH);
        body.add(middle, BorderLayout.CENTER);
        body.add(buttons, BorderLayout.SOUTH);

        mainPanel.add(header, BorderLayout.NORTH);
        mainPanel.add(body, BorderLayout.CENTER);
        setContentPane(mainPanel);

        // F5 shortcut to refresh dashboard
        getRootPane().registerKeyboardAction(
                e -> refreshDashboard(),
                KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        refreshDashboard();

        if (manager.getLastError() != null) {
            JOptionPane.showMessageDialog(this, manager.getLastError(),
                    "Load Warning", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void openAppointmentForm() {
        if (activeForm != null && activeForm.isDisplayable()) {
            activeForm.toFront();
            activeForm.requestFocus();
            return;
        }
        activeForm = new AppointmentForm();
        activeForm.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                activeForm = null;
                refreshDashboard();
            }
        });
        activeForm.setVisible(true);
    }

    private void refreshDashboard() {
        ArrayList<Appointment> list = manager.getAppointments();
        TreeMap<String, Integer> counts = new TreeMap<>();
        TreeSet<String> doctors = new TreeSet<>();
        String todayStr = LocalDate.now().format(DATE_FORMAT);
        int todayCount = 0;

        for (Appointment a : list) {
            counts.merge(a.getDepartment(), 1, Integer::sum);
            doctors.add(a.getDoctor());
            if (todayStr.equals(a.getDate())) {
                todayCount++;
            }
        }
        totalValue.setText(String.valueOf(list.size()));
        todayValue.setText(String.valueOf(todayCount));
        departmentValue.setText(String.valueOf(counts.size()));
        doctorValue.setText(String.valueOf(doctors.size()));

        departmentModel.setRowCount(0);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            departmentModel.addRow(new Object[]{e.getKey(), e.getValue()});
        }
        chart.setData(counts);
    }

    private JPanel makeCard(String text, JLabel value, Color accent) {
        JPanel card = new JPanel(new GridLayout(2, 1));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, accent),
                new EmptyBorder(12, 15, 12, 15)));
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setForeground(Color.DARK_GRAY);
        value.setFont(new Font("SansSerif", Font.BOLD, 30));
        value.setForeground(accent);
        card.add(label);
        card.add(value);
        return card;
    }

    private JPanel wrap(String heading, JComponent content) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));
        JLabel label = new JLabel(heading);
        label.setFont(new Font("SansSerif", Font.BOLD, 14));
        panel.add(label, BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    private JButton makeButton(String text, Color color) {
        JButton b = new JButton(text);
        b.setBackground(color);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        return b;
    }

    // Simple horizontal bar chart drawn with Graphics2D
    private class DepartmentChart extends JPanel {
        private static final int ROW_HEIGHT = 40;
        private Map<String, Integer> data = new TreeMap<>();
        private final Color[] colors = {blue, green, purple,
            new Color(220, 135, 35), new Color(190, 55, 65), new Color(40, 150, 170)};

        DepartmentChart() { setBackground(Color.WHITE); }

        void setData(Map<String, Integer> data) {
            this.data = data;
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            int height = Math.max(180, data.size() * ROW_HEIGHT + 25);
            return new Dimension(350, height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (data.isEmpty()) {
                g2.setColor(Color.GRAY);
                g2.drawString("No appointments yet", 20, 30);
                return;
            }
            int max = 1;
            for (int v : data.values()) max = Math.max(max, v);
            int y = 15, labelWidth = 135, maxBar = Math.max(40, getWidth() - labelWidth - 60), i = 0;
            for (Map.Entry<String, Integer> e : data.entrySet()) {
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(e.getKey(), 10, y + 18);
                int barWidth = (int) ((double) e.getValue() / max * maxBar);
                g2.setColor(colors[i % colors.length]);
                g2.fillRect(labelWidth, y, Math.max(barWidth, 4), 24);
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(String.valueOf(e.getValue()), labelWidth + barWidth + 8, y + 17);
                y += ROW_HEIGHT;
                i++;
            }
        }
    }
}
