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
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.regex.Pattern;

public class AppointmentForm extends JFrame {

    private final AppointmentManager manager = AppointmentManager.getInstance();

    private JTextField nameField, patientIdField, ageField, phoneField, dateField, searchField;
    private JRadioButton maleButton, femaleButton, otherButton;
    private ButtonGroup genderGroup;
    private JComboBox<String> departmentCombo, doctorCombo, slotCombo;
    private JTextArea reasonArea;
    private JTable appointmentTable;
    private DefaultTableModel tableModel;
    private JLabel tableCountLabel;
    private String selectedId = null;   // appointment chosen by Search or table click

    private final Color navy = new Color(25, 45, 80);
    private final Color blue = new Color(45, 105, 180);
    private final Color green = new Color(35, 145, 90);
    private final Color orange = new Color(220, 135, 35);
    private final Color red = new Color(190, 55, 65);
    private final Color lightBackground = new Color(245, 247, 250);

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT);

    public AppointmentForm() {
        setTitle("Hospital Appointment Management System");
        setSize(1080, 800);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleWindowClose();
            }
        });

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(lightBackground);

        // Heading (NORTH)
        JPanel header = new JPanel(new GridLayout(2, 1));
        header.setBackground(navy);
        header.setBorder(new EmptyBorder(15, 25, 15, 25));
        JLabel title = new JLabel("HOSPITAL APPOINTMENT MANAGEMENT SYSTEM");
        title.setFont(new Font("SansSerif", Font.BOLD, 22));
        title.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Book, search, reschedule and cancel patient appointments");
        sub.setForeground(new Color(200, 215, 235));
        header.add(title);
        header.add(sub);

        // Form (CENTER) + table
        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setBackground(lightBackground);
        center.setBorder(new EmptyBorder(12, 20, 12, 20));
        center.add(buildForm(), BorderLayout.NORTH);
        center.add(buildTable(), BorderLayout.CENTER);

        mainPanel.add(header, BorderLayout.NORTH);
        mainPanel.add(center, BorderLayout.CENTER);
        setContentPane(mainPanel);

        // Keyboard shortcuts: Esc to clear form, F5 to refresh table
        getRootPane().registerKeyboardAction(
                e -> clearForm(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(
                e -> {
                    searchField.setText("");
                    refreshTable(manager.getAppointments());
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        refreshTable(manager.getAppointments());
        updateDoctors();
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 235)),
                new EmptyBorder(12, 15, 12, 15)));

        nameField = new JTextField(15);
        patientIdField = new JTextField(15);
        ageField = new JTextField(15);
        phoneField = new JTextField(15);
        dateField = new JTextField(15);
        dateField.setToolTipText("Format: dd-MM-yyyy");

        maleButton = new JRadioButton("Male");
        femaleButton = new JRadioButton("Female");
        otherButton = new JRadioButton("Other");
        maleButton.setOpaque(false);
        femaleButton.setOpaque(false);
        otherButton.setOpaque(false);
        genderGroup = new ButtonGroup();
        genderGroup.add(maleButton);
        genderGroup.add(femaleButton);
        genderGroup.add(otherButton);
        JPanel genderPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        genderPanel.setOpaque(false);
        genderPanel.add(maleButton);
        genderPanel.add(femaleButton);
        genderPanel.add(otherButton);

        departmentCombo = new JComboBox<>(AppointmentManager.DOCTORS.keySet().toArray(new String[0]));
        doctorCombo = new JComboBox<>();
        slotCombo = new JComboBox<>(AppointmentManager.SLOTS);
        departmentCombo.addItemListener(e -> {
            if (e.getStateChange() == java.awt.event.ItemEvent.SELECTED) updateDoctors();
        });

        reasonArea = new JTextArea(3, 15);
        reasonArea.setLineWrap(true);
        reasonArea.setWrapStyleWord(true);
        JScrollPane reasonScroll = new JScrollPane(reasonArea);

        addRow(form, 0, "Patient Name", nameField, "Patient ID (e.g. P101)", patientIdField);
        addRow(form, 1, "Age", ageField, "Phone Number", phoneField);
        addRow(form, 2, "Gender", genderPanel, "Department", departmentCombo);
        addRow(form, 3, "Doctor", doctorCombo, "Appointment Date (dd-MM-yyyy)", dateField);
        addRow(form, 4, "Time Slot", slotCombo, "Reason / Symptoms", reasonScroll);

        // Buttons
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
        buttons.setOpaque(false);
        JButton bookButton = styleButton("Book", green);
        JButton searchButton = styleButton("Search", blue);
        JButton rescheduleButton = styleButton("Reschedule", orange);
        JButton cancelButton = styleButton("Cancel", red);
        JButton clearButton = styleButton("Clear (Esc)", navy);
        bookButton.addActionListener(e -> bookAppointment());
        searchButton.addActionListener(e -> searchAppointment());
        rescheduleButton.addActionListener(e -> rescheduleAppointment());
        cancelButton.addActionListener(e -> cancelAppointment());
        clearButton.addActionListener(e -> clearForm());
        buttons.add(bookButton);
        buttons.add(searchButton);
        buttons.add(rescheduleButton);
        buttons.add(cancelButton);
        buttons.add(clearButton);

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 5; c.gridwidth = 4;
        c.insets = new Insets(10, 0, 0, 0);
        form.add(buttons, c);
        return form;
    }

    private JPanel buildTable() {
        tableModel = new DefaultTableModel(new String[]{
                "Appt ID", "Patient Name", "Patient ID", "Age", "Gender",
                "Phone", "Department", "Doctor", "Date", "Time Slot", "Reason"
        }, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        appointmentTable = new JTable(tableModel);
        appointmentTable.setRowHeight(24);
        appointmentTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        appointmentTable.getTableHeader().setBackground(navy);
        appointmentTable.getTableHeader().setForeground(Color.WHITE);
        appointmentTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && appointmentTable.getSelectedRow() >= 0) {
                String id = (String) tableModel.getValueAt(appointmentTable.getSelectedRow(), 0);
                fillForm(manager.findById(id));
            }
        });

        // Search / filter bar above table
        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setOpaque(false);

        tableCountLabel = new JLabel("Booked Appointments (0)");
        tableCountLabel.setFont(new Font("SansSerif", Font.BOLD, 13));

        JPanel searchBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        searchBar.setOpaque(false);
        searchField = new JTextField(20);
        searchField.setToolTipText("Filter by Appt ID, Patient ID, Name, Phone, Doctor, or Department");
        searchField.addActionListener(e -> applyTableFilter());

        JButton filterBtn = new JButton("Filter");
        filterBtn.setBackground(blue);
        filterBtn.setForeground(Color.WHITE);
        filterBtn.setFocusPainted(false);
        filterBtn.addActionListener(e -> applyTableFilter());

        JButton resetBtn = new JButton("Show All");
        resetBtn.setBackground(navy);
        resetBtn.setForeground(Color.WHITE);
        resetBtn.setFocusPainted(false);
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            refreshTable(manager.getAppointments());
        });

        searchBar.add(new JLabel("Filter:"));
        searchBar.add(searchField);
        searchBar.add(filterBtn);
        searchBar.add(resetBtn);

        topBar.add(tableCountLabel, BorderLayout.WEST);
        topBar.add(searchBar, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setOpaque(false);
        panel.add(topBar, BorderLayout.NORTH);
        panel.add(new JScrollPane(appointmentTable), BorderLayout.CENTER);
        return panel;
    }

    private void applyTableFilter() {
        String query = searchField.getText().trim();
        List<Appointment> matches = manager.search(query);
        refreshTable(matches);
    }

    // Adds a label + component pair on the left and another pair on the right
    private void addRow(JPanel p, int row, String l1, JComponent c1, String l2, JComponent c2) {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridy = row;
        g.gridx = 0; g.weightx = 0; p.add(boldLabel(l1), g);
        g.gridx = 1; g.weightx = 1; p.add(c1, g);
        g.gridx = 2; g.weightx = 0; p.add(boldLabel(l2), g);
        g.gridx = 3; g.weightx = 1; p.add(c2, g);
    }

    private JLabel boldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", Font.BOLD, 12));
        return l;
    }

    private JButton styleButton(String text, Color color) {
        JButton b = new JButton(text);
        b.setBackground(color);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        b.setPreferredSize(new Dimension(115, 32));
        return b;
    }

    private void updateDoctors() {
        doctorCombo.removeAllItems();
        String dept = (String) departmentCombo.getSelectedItem();
        if (dept != null && AppointmentManager.DOCTORS.containsKey(dept)) {
            for (String d : AppointmentManager.DOCTORS.get(dept)) {
                doctorCombo.addItem(d);
            }
        }
    }

    // ---------- Validation ----------
    private boolean validateForm(String ignoreId) {
        String name = nameField.getText().trim();
        String pid = patientIdField.getText().trim();
        String age = ageField.getText().trim();
        String phone = phoneField.getText().trim();
        String date = dateField.getText().trim();

        if (name.isEmpty()) return fail("Please enter the patient name.", nameField);
        if (pid.isEmpty()) return fail("Please enter the patient ID.", patientIdField);
        if (!Pattern.matches("^[A-Za-z]{1,3}\\d{2,6}$", pid))
            return fail("Patient ID must be letters followed by digits, e.g. P101.", patientIdField);
        if (age.isEmpty()) return fail("Please enter the age.", ageField);
        try {
            int value = Integer.parseInt(age);
            if (value < 0 || value > 120)
                return fail("Age must be between 0 and 120.", ageField);
        } catch (NumberFormatException ex) {
            return fail("Age must be a valid number.", ageField);
        }
        if (getGender().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select a gender.", "Validation Error",
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }
        if (!phone.matches("\\d{10}"))
            return fail("Phone number must be exactly 10 digits.", phoneField);
        if (date.isEmpty()) return fail("Please enter the appointment date.", dateField);
        try {
            LocalDate d = LocalDate.parse(date, DATE_FORMAT);
            if (d.isBefore(LocalDate.now()))
                return fail("Appointment date cannot be in the past.", dateField);
        } catch (DateTimeParseException ex) {
            return fail("Enter a valid date in dd-MM-yyyy format.", dateField);
        }
        String doctor = (String) doctorCombo.getSelectedItem();
        String slot = (String) slotCombo.getSelectedItem();
        if (manager.isSlotBooked(doctor, date, slot, ignoreId)) {
            JOptionPane.showMessageDialog(this,
                    doctor + " is already booked on " + date + " at " + slot
                            + ".\nPlease choose another time slot or doctor.",
                    "Slot Not Available", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        return true;
    }

    private boolean fail(String message, JComponent field) {
        JOptionPane.showMessageDialog(this, message, "Validation Error", JOptionPane.ERROR_MESSAGE);
        field.requestFocus();
        return false;
    }

    private String getGender() {
        if (maleButton.isSelected()) return "Male";
        if (femaleButton.isSelected()) return "Female";
        if (otherButton.isSelected()) return "Other";
        return "";
    }

    private Appointment readForm(String id) {
        int age = Integer.parseInt(ageField.getText().trim());
        return new Appointment(id, nameField.getText().trim(), patientIdField.getText().trim().toUpperCase(),
                age, getGender(), phoneField.getText().trim(),
                (String) departmentCombo.getSelectedItem(), (String) doctorCombo.getSelectedItem(),
                dateField.getText().trim(), (String) slotCombo.getSelectedItem(),
                reasonArea.getText().trim());
    }

    private void setDemographicsEditable(boolean editable) {
        nameField.setEditable(editable);
        patientIdField.setEditable(editable);
        ageField.setEditable(editable);
        maleButton.setEnabled(editable);
        femaleButton.setEnabled(editable);
        otherButton.setEnabled(editable);
    }

    // ---------- Button actions ----------
    private void bookAppointment() {
        if (selectedId != null) {
            JOptionPane.showMessageDialog(this,
                    "An existing appointment (" + selectedId + ") is currently selected.\n"
                    + "Click 'Clear' first to book a new appointment, or click 'Reschedule' to update it.",
                    "Appointment Selected", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (!validateForm(null)) return;
        Appointment a = readForm(manager.nextId());
        if (!manager.addAppointment(a)) {
            JOptionPane.showMessageDialog(this, manager.getLastError(),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        searchField.setText("");
        refreshTable(manager.getAppointments());
        JTextArea summary = new JTextArea(
                "Appointment ID : " + a.getAppointmentId() + "\n"
                + "Patient       : " + a.getPatientName() + " (" + a.getPatientId() + ")\n"
                + "Age / Gender  : " + a.getAge() + " / " + a.getGender() + "\n"
                + "Phone         : " + a.getPhone() + "\n"
                + "Department    : " + a.getDepartment() + "\n"
                + "Doctor        : " + a.getDoctor() + "\n"
                + "Date and Time : " + a.getDate() + ", " + a.getTimeSlot() + "\n"
                + "Reason        : " + (a.getReason().isEmpty() ? "-" : a.getReason()));
        summary.setEditable(false);
        summary.setFont(new Font("Monospaced", Font.PLAIN, 13));
        JOptionPane.showMessageDialog(this, summary, "Appointment Booked Successfully",
                JOptionPane.INFORMATION_MESSAGE);
        clearForm();
    }

    private void searchAppointment() {
        String pid = patientIdField.getText().trim().toUpperCase();
        String name = nameField.getText().trim();

        if (!pid.isEmpty()) {
            // Support searching by Appointment ID (e.g. APT001) or Patient ID (e.g. P101)
            if (pid.startsWith("APT")) {
                Appointment byId = manager.findById(pid);
                if (byId == null) {
                    JOptionPane.showMessageDialog(this, "No appointment found with ID " + pid + ".",
                            "Not Found", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    fillForm(byId);
                }
                return;
            }

            List<Appointment> matches = manager.findAllByPatientId(pid);
            if (matches.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No appointment found for patient ID " + pid + ".",
                        "Not Found", JOptionPane.INFORMATION_MESSAGE);
            } else if (matches.size() == 1) {
                fillForm(matches.get(0));
            } else {
                refreshTable(matches);
                fillForm(matches.get(0));
                JOptionPane.showMessageDialog(this,
                        "Found " + matches.size() + " appointments for " + pid
                        + ".\nAll matches are shown in the table below.",
                        "Multiple Appointments Found", JOptionPane.INFORMATION_MESSAGE);
            }
            return;
        }

        if (!name.isEmpty()) {
            List<Appointment> matches = manager.search(name);
            if (matches.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No appointments found matching \"" + name + "\".",
                        "Not Found", JOptionPane.INFORMATION_MESSAGE);
            } else {
                refreshTable(matches);
                fillForm(matches.get(0));
            }
            return;
        }

        fail("Enter a Patient ID, Appointment ID (in Patient ID field), or Patient Name to search.", patientIdField);
    }

    private void rescheduleAppointment() {
        if (selectedId == null) {
            JOptionPane.showMessageDialog(this,
                    "Select an appointment from the table or use Search first.",
                    "No Appointment Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Appointment existing = manager.findById(selectedId);
        if (existing == null) {
            JOptionPane.showMessageDialog(this, "Selected appointment no longer exists.",
                    "Error", JOptionPane.ERROR_MESSAGE);
            clearForm();
            return;
        }
        if (!validateForm(selectedId)) return;

        // Preserve patient demographics; only update phone, schedule, and reason
        Appointment updated = new Appointment(
                existing.getAppointmentId(),
                existing.getPatientName(),
                existing.getPatientId(),
                existing.getAge(),
                existing.getGender(),
                phoneField.getText().trim(),
                (String) departmentCombo.getSelectedItem(),
                (String) doctorCombo.getSelectedItem(),
                dateField.getText().trim(),
                (String) slotCombo.getSelectedItem(),
                reasonArea.getText().trim());

        if (!manager.updateAppointment(updated)) {
            JOptionPane.showMessageDialog(this, manager.getLastError(),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        searchField.setText("");
        refreshTable(manager.getAppointments());
        JOptionPane.showMessageDialog(this, "Appointment " + selectedId + " rescheduled successfully.");
        clearForm();
    }

    private void cancelAppointment() {
        if (selectedId == null) {
            JOptionPane.showMessageDialog(this,
                    "Select an appointment from the table or use Search first.",
                    "No Appointment Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Cancel appointment " + selectedId + "?", "Confirm Cancel", JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            if (!manager.deleteAppointment(selectedId)) {
                JOptionPane.showMessageDialog(this, manager.getLastError(),
                        "Save Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            searchField.setText("");
            refreshTable(manager.getAppointments());
            clearForm();
        }
    }

    private void clearForm() {
        nameField.setText("");
        patientIdField.setText("");
        ageField.setText("");
        phoneField.setText("");
        dateField.setText("");
        reasonArea.setText("");
        genderGroup.clearSelection();
        departmentCombo.setSelectedIndex(0);
        updateDoctors();
        slotCombo.setSelectedIndex(0);
        appointmentTable.clearSelection();
        selectedId = null;
        setDemographicsEditable(true);
        nameField.requestFocus();
    }

    private void fillForm(Appointment a) {
        if (a == null) return;
        selectedId = a.getAppointmentId();
        nameField.setText(a.getPatientName());
        patientIdField.setText(a.getPatientId());
        ageField.setText(String.valueOf(a.getAge()));
        phoneField.setText(a.getPhone());
        dateField.setText(a.getDate());
        reasonArea.setText(a.getReason());
        if ("Male".equals(a.getGender())) maleButton.setSelected(true);
        else if ("Female".equals(a.getGender())) femaleButton.setSelected(true);
        else otherButton.setSelected(true);
        departmentCombo.setSelectedItem(a.getDepartment());
        updateDoctors();
        doctorCombo.setSelectedItem(a.getDoctor());
        slotCombo.setSelectedItem(a.getTimeSlot());
        setDemographicsEditable(false);
    }

    private void refreshTable(List<Appointment> list) {
        tableModel.setRowCount(0);
        for (Appointment a : list) {
            tableModel.addRow(new Object[]{
                a.getAppointmentId(), a.getPatientName(), a.getPatientId(),
                a.getAge(), a.getGender(), a.getPhone(),
                a.getDepartment(), a.getDoctor(), a.getDate(), a.getTimeSlot(), a.getReason()
            });
        }
        tableCountLabel.setText("Booked Appointments (" + list.size() + ")");
    }

    private void handleWindowClose() {
        boolean hasUnsavedDraft = selectedId == null && (
                !nameField.getText().trim().isEmpty()
                || !patientIdField.getText().trim().isEmpty()
                || !ageField.getText().trim().isEmpty()
                || !phoneField.getText().trim().isEmpty()
                || !dateField.getText().trim().isEmpty()
                || !reasonArea.getText().trim().isEmpty());
        if (hasUnsavedDraft) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "You have unsaved form data. Close anyway?",
                    "Confirm Close", JOptionPane.YES_NO_OPTION);
            if (choice != JOptionPane.YES_OPTION) return;
        }
        dispose();
    }
}
