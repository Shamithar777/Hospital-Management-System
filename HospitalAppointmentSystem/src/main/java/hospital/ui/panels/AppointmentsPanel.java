package hospital.ui.panels;

import hospital.dao.*;
import hospital.model.*;
import hospital.model.enums.AppointmentStatus;
import hospital.model.enums.QueueStatus;
import hospital.security.SessionManager;
import hospital.service.AppointmentService;
import hospital.service.ReportExportService;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Appointment Management & Smart Scheduling module.
 */
public class AppointmentsPanel extends BasePanel {
    private static final DateTimeFormatter STRICT_DATE =
            DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final AppointmentDao appointmentDao = new AppointmentDao();
    private final PatientDao patientDao = new PatientDao();
    private final DepartmentDao departmentDao = new DepartmentDao();
    private final DoctorDao doctorDao = new DoctorDao();
    private final QueueDao queueDao = new QueueDao();
    private final AppointmentService appointmentService = new AppointmentService();

    private ModernComboBox<Patient> patientCombo;
    private ModernComboBox<Department> departmentCombo;
    private ModernComboBox<Doctor> doctorCombo;
    private ModernComboBox<String> slotCombo;
    private ModernComboBox<String> priorityCombo;
    private ModernComboBox<AppointmentStatus> statusCombo;
    private ModernTextField dateField, reasonField;
    private SearchField searchField;
    private ModernTable table;
    private String selectedCode = null;

    public AppointmentsPanel() {
        PageHeader header = new PageHeader(
                "Appointment Management",
                "Book, reschedule, cancel, check-in, and generate QR confirmations");

        searchField = new SearchField(20, "Search Appt ID, Patient, Doctor...");
        searchField.addActionListener(e -> performSearch());
        ModernButton searchBtn = new ModernButton("Search", ModernButton.Variant.SECONDARY,
                AppIcons.of(AppIcons.Type.SEARCH, 14, Color.WHITE));
        searchBtn.addActionListener(e -> performSearch());
        ModernButton allBtn = new ModernButton("Show All", ModernButton.Variant.GHOST);
        allBtn.addActionListener(e -> { searchField.setText(""); refreshData(); });

        header.addAction(searchField);
        header.addAction(searchBtn);
        header.addAction(allBtn);
        add(header, BorderLayout.NORTH);

        // Form Card
        ModernCard formCard = new ModernCard(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 8, 5, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        patientCombo = new ModernComboBox<>();
        departmentCombo = new ModernComboBox<>();
        doctorCombo = new ModernComboBox<>();
        slotCombo = new ModernComboBox<>(AppointmentService.STANDARD_SLOTS);
        priorityCombo = new ModernComboBox<>(new String[]{"NORMAL", "URGENT"});
        statusCombo = new ModernComboBox<>(AppointmentStatus.values());
        dateField = new ModernTextField(LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")), 12);
        dateField.setToolTipText("Required format: dd-MM-yyyy");
        reasonField = new ModernTextField(18, "Reason / symptoms");

        departmentCombo.addActionListener(e -> reloadDoctorsForDepartmentAsync());

        addPair(formCard, g, 0, "Patient *", patientCombo, "Department *", departmentCombo);
        addPair(formCard, g, 1, "Doctor *", doctorCombo, "Date (dd-MM-yyyy) *", dateField);
        addPair(formCard, g, 2, "Time Slot *", slotCombo, "Priority", priorityCombo);
        addPair(formCard, g, 3, "Reason", reasonField, "Status", statusCombo);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        actions.setOpaque(false);
        ModernButton bookBtn = new ModernButton("Book", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton reschedBtn = new ModernButton("Reschedule", ModernButton.Variant.WARNING);
        ModernButton cancelBtn = new ModernButton("Cancel Appt", ModernButton.Variant.DANGER);
        ModernButton statusBtn = new ModernButton("Update Status", ModernButton.Variant.SECONDARY);
        ModernButton suggestBtn = new ModernButton("Suggest Slots", ModernButton.Variant.PRIMARY);
        ModernButton checkInBtn = new ModernButton("Check-In", ModernButton.Variant.PRIMARY);
        ModernButton qrBtn = new ModernButton("QR Code", ModernButton.Variant.GHOST,
                AppIcons.themed(AppIcons.Type.QR, 14));
        ModernButton clearBtn = new ModernButton("Clear", ModernButton.Variant.GHOST);

        bookBtn.addActionListener(e -> bookAppointment());
        reschedBtn.addActionListener(e -> rescheduleAppointment());
        cancelBtn.addActionListener(e -> cancelAppointment());
        statusBtn.addActionListener(e -> updateStatusAction());
        suggestBtn.addActionListener(e -> suggestSlotsAction());
        checkInBtn.addActionListener(e -> checkInToQueue());
        qrBtn.addActionListener(e -> showQrConfirmation());
        clearBtn.addActionListener(e -> clearForm());

        actions.add(bookBtn);
        actions.add(reschedBtn);
        actions.add(cancelBtn);
        actions.add(statusBtn);
        actions.add(suggestBtn);
        actions.add(checkInBtn);
        actions.add(qrBtn);
        actions.add(clearBtn);

        g.gridx = 0; g.gridy = 4; g.gridwidth = 4;
        formCard.add(actions, g);

        // ModernTable with Context Menu
        table = new ModernTable(new String[]{
                "Appt ID", "Pat ID", "Patient Name", "Phone", "Department", "Doctor", "Date", "Slot", "Priority", "Status", "Reason"
        }, 25, "No appointments found", "Book a new appointment or clear your search filter.");
        table.setColumnWidths(76, 66, 132, 102, 122, 132, 96, 82, 82, 112, 120);

        JPopupMenu menu = new JPopupMenu();
        JMenuItem miCheckIn = new JMenuItem("Check-In to Queue");
        JMenuItem miQr = new JMenuItem("Show QR Confirmation");
        JMenuItem miCancel = new JMenuItem("Cancel Appointment");
        miCheckIn.addActionListener(e -> checkInToQueue());
        miQr.addActionListener(e -> showQrConfirmation());
        miCancel.addActionListener(e -> cancelAppointment());
        menu.add(miCheckIn);
        menu.add(miQr);
        menu.addSeparator();
        menu.add(miCancel);
        table.setContextMenu(menu);

        table.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getTable().getSelectedRow() >= 0) {
                Object val = table.getSelectedValueAt(0);
                if (val != null) {
                    selectedCode = val.toString();
                    loadSelectedIntoFormAsync(selectedCode);
                }
            }
        });

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(formCard, BorderLayout.NORTH);
        center.add(table, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(() -> {
            Payload p = new Payload();
            p.patients = patientDao.findAll(true);
            p.departments = departmentDao.findAll(true);
            p.appointments = appointmentDao.findAll();
            return p;
        }, p -> {
            patientCombo.removeAllItems();
            for (Patient pat : p.patients) patientCombo.addItem(pat);
            departmentCombo.removeAllItems();
            for (Department d : p.departments) departmentCombo.addItem(d);
            reloadDoctorsForDepartmentAsync();
            populateTable(p.appointments);
        });
    }

    private void reloadDoctorsForDepartmentAsync() {
        Department d = (Department) departmentCombo.getSelectedItem();
        if (d == null) {
            doctorCombo.removeAllItems();
            return;
        }
        int deptId = d.getDepartmentId();
        runAsync(() -> doctorDao.findByDepartment(deptId, true), docs -> {
            doctorCombo.removeAllItems();
            for (Doctor doc : docs) doctorCombo.addItem(doc);
        });
    }

    private void populateTable(List<Appointment> list) {
        List<Object[]> rows = new ArrayList<>();
        for (Appointment a : list) {
            rows.add(new Object[]{
                    a.getAppointmentId(), a.getPatientId(), a.getPatientName(), a.getPhone(),
                    a.getDepartment(), a.getDoctor(), a.getDate(), a.getTimeSlot(),
                    a.getPriority(), a.getStatus(), a.getReason()
            });
        }
        table.setRows(rows);
    }

    private void performSearch() {
        table.setLoading(true);
        String q = searchField.getText();
        runAsync(() -> appointmentService.searchAppointments(q), this::populateTable);
    }

    private void loadSelectedIntoFormAsync(String code) {
        runAsync(() -> {
            Appointment a = appointmentDao.findByCode(code);
            if (a == null) return null;
            List<Doctor> docs = doctorDao.findByDepartment(a.getDepartmentDbId(), true);
            return new Object[]{a, docs};
        }, res -> {
            if (res == null) return;
            Appointment a = (Appointment) res[0];
            @SuppressWarnings("unchecked")
            List<Doctor> docs = (List<Doctor>) res[1];

            for (int i = 0; i < patientCombo.getItemCount(); i++) {
                if (patientCombo.getItemAt(i).getId() == a.getPatientDbId()) {
                    patientCombo.setSelectedIndex(i);
                    break;
                }
            }
            for (int i = 0; i < departmentCombo.getItemCount(); i++) {
                if (departmentCombo.getItemAt(i).getDepartmentId() == a.getDepartmentDbId()) {
                    departmentCombo.setSelectedIndex(i);
                    break;
                }
            }
            doctorCombo.removeAllItems();
            for (Doctor d : docs) doctorCombo.addItem(d);
            for (int i = 0; i < doctorCombo.getItemCount(); i++) {
                if (doctorCombo.getItemAt(i).getId() == a.getDoctorDbId()) {
                    doctorCombo.setSelectedIndex(i);
                    break;
                }
            }
            dateField.setText(a.getDate());
            slotCombo.setSelectedItem(a.getTimeSlot());
            priorityCombo.setSelectedItem(a.getPriority());
            statusCombo.setSelectedItem(a.getStatus());
            reasonField.setText(a.getReason());
        });
    }

    private LocalDate parseStrictDate() {
        try {
            return LocalDate.parse(dateField.getText().trim(), STRICT_DATE);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Enter a valid date in dd-MM-yyyy format.");
        }
    }

    private void bookAppointment() {
        Patient pat = (Patient) patientCombo.getSelectedItem();
        Department dept = (Department) departmentCombo.getSelectedItem();
        Doctor doc = (Doctor) doctorCombo.getSelectedItem();
        if (pat == null || dept == null || doc == null) {
            JOptionPane.showMessageDialog(this, "Select patient, department, and doctor.");
            return;
        }
        try {
            LocalDate date = parseStrictDate();
            Appointment a = new Appointment();
            a.setPatientDbId(pat.getId());
            a.setDepartmentDbId(dept.getDepartmentId());
            a.setDoctorDbId(doc.getId());
            a.setAppointmentDate(date);
            a.setTimeSlot((String) slotCombo.getSelectedItem());
            a.setPriority((String) priorityCombo.getSelectedItem());
            a.setReason(reasonField.getText().trim());
            a.setStatus(AppointmentStatus.BOOKED);

            runAsync(() -> appointmentService.bookAppointment(a, SessionManager.getCurrentUserId()), created -> {
                JOptionPane.showMessageDialog(this,
                        "Booked " + created.getAppointmentId() + " for " + created.getPatientName(),
                        "Booked", JOptionPane.INFORMATION_MESSAGE);
                clearForm();
                refreshData();
            });
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void rescheduleAppointment() {
        if (selectedCode == null) {
            JOptionPane.showMessageDialog(this, "Select an appointment from the table first.");
            return;
        }
        Department dept = (Department) departmentCombo.getSelectedItem();
        Doctor doc = (Doctor) doctorCombo.getSelectedItem();
        try {
            LocalDate date = parseStrictDate();
            String slot = (String) slotCombo.getSelectedItem();
            String reason = reasonField.getText().trim();
            runAsync(() -> appointmentService.rescheduleAppointment(
                    selectedCode, doc.getId(), dept.getDepartmentId(), date, slot, reason,
                    SessionManager.getCurrentUserId()), updated -> {
                JOptionPane.showMessageDialog(this, "Rescheduled " + updated.getAppointmentId());
                clearForm();
                refreshData();
            });
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Reschedule Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cancelAppointment() {
        if (selectedCode == null) {
            JOptionPane.showMessageDialog(this, "Select an appointment first.");
            return;
        }
        int ok = JOptionPane.showConfirmDialog(this, "Cancel appointment " + selectedCode + "?",
                "Confirm Cancel", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        runAsync(() -> {
            appointmentService.cancelAppointment(selectedCode, "Cancelled by staff/user", SessionManager.getCurrentUserId());
            return null;
        }, v -> {
            clearForm();
            refreshData();
        });
    }

    private void updateStatusAction() {
        if (selectedCode == null) {
            JOptionPane.showMessageDialog(this, "Select an appointment first.");
            return;
        }
        AppointmentStatus target = (AppointmentStatus) statusCombo.getSelectedItem();
        runAsync(() -> {
            appointmentService.updateStatus(selectedCode, target, "Status updated via UI", SessionManager.getCurrentUserId());
            return null;
        }, v -> refreshData());
    }

    private void suggestSlotsAction() {
        Doctor doc = (Doctor) doctorCombo.getSelectedItem();
        if (doc == null) return;
        try {
            LocalDate date = parseStrictDate();
            runAsync(() -> appointmentService.suggestAvailableSlots(doc.getId(), date), slots -> {
                if (slots.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "No available slots for " + doc.getFullName() + " on " + date);
                } else {
                    String picked = (String) JOptionPane.showInputDialog(this,
                            "Available slots for " + doc.getFullName() + " on " + date + ":",
                            "Smart Slot Recommendation", JOptionPane.QUESTION_MESSAGE, null,
                            slots.toArray(), slots.get(0));
                    if (picked != null) slotCombo.setSelectedItem(picked);
                }
            });
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Date Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void checkInToQueue() {
        if (selectedCode == null) {
            JOptionPane.showMessageDialog(this, "Select an appointment to check in.");
            return;
        }
        runAsync(() -> {
            Appointment a = appointmentDao.findByCode(selectedCode);
            if (a == null) throw new IllegalArgumentException("Appointment not found");
            if (a.getStatus().canTransitionTo(AppointmentStatus.CHECKED_IN)) {
                appointmentService.updateStatus(selectedCode, AppointmentStatus.CHECKED_IN,
                        "Checked in to queue", SessionManager.getCurrentUserId());
            }
            QueueToken qt = new QueueToken();
            qt.setTokenDate(LocalDate.now());
            qt.setAppointmentId(a.getDbId());
            qt.setPatientId(a.getPatientDbId());
            qt.setDoctorId(a.getDoctorDbId());
            qt.setDepartmentId(a.getDepartmentDbId());
            qt.setPriority(a.getPriority());
            qt.setStatus(QueueStatus.WAITING);
            qt.setEstimatedWaitMins(15);
            return queueDao.issueToken(qt);
        }, token -> {
            JOptionPane.showMessageDialog(this,
                    "Checked in! Issued Queue Token: " + token.getTokenNumber(),
                    "Queue Check-In", JOptionPane.INFORMATION_MESSAGE);
            refreshData();
        });
    }

    private void showQrConfirmation() {
        if (selectedCode == null) {
            JOptionPane.showMessageDialog(this, "Select an appointment to generate a QR confirmation.");
            return;
        }
        runAsync(() -> appointmentDao.findByCode(selectedCode), a -> {
            if (a == null) return;
            String payload = "HAMS3|" + a.getAppointmentId() + "|" + a.getPatientId() + "|"
                    + a.getDoctor() + "|" + a.getDate() + "|" + a.getTimeSlot() + "|" + a.getStatus();
            BufferedImage qr = ReportExportService.generateQrImage(payload, 220);
            JPanel p = new JPanel(new BorderLayout(10, 10));
            p.add(new JLabel(new ImageIcon(qr)), BorderLayout.CENTER);
            p.add(new JLabel("<html><b>" + a.getAppointmentId() + "</b> - " + a.getPatientName()
                    + "<br/>" + a.getDoctor() + " (" + a.getDate() + " " + a.getTimeSlot() + ")</html>",
                    SwingConstants.CENTER), BorderLayout.SOUTH);
            JOptionPane.showMessageDialog(this, p, "QR Appointment Confirmation", JOptionPane.PLAIN_MESSAGE);
        });
    }

    private void clearForm() {
        selectedCode = null;
        reasonField.setText("");
        dateField.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")));
        table.getTable().clearSelection();
    }

    private void addPair(JPanel p, GridBagConstraints g, int row, String l1, JComponent c1, String l2, JComponent c2) {
        g.gridy = row;
        JLabel lbl1 = new JLabel(l1);
        lbl1.setFont(DesignTokens.FONT_BODY_BOLD);
        lbl1.setForeground(DesignTokens.textSecondary());
        JLabel lbl2 = new JLabel(l2);
        lbl2.setFont(DesignTokens.FONT_BODY_BOLD);
        lbl2.setForeground(DesignTokens.textSecondary());
        g.gridx = 0; g.weightx = 0; p.add(lbl1, g);
        g.gridx = 1; g.weightx = 1; p.add(c1, g);
        g.gridx = 2; g.weightx = 0; p.add(lbl2, g);
        g.gridx = 3; g.weightx = 1; p.add(c2, g);
    }

    private static class Payload {
        List<Patient> patients;
        List<Department> departments;
        List<Appointment> appointments;
    }
}
