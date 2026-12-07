package hospital.ui.panels;

import hospital.dao.AppointmentDao;
import hospital.dao.AuditLogDao;
import hospital.dao.PatientDao;
import hospital.model.Appointment;
import hospital.model.Patient;
import hospital.security.SessionManager;
import hospital.service.AppointmentService;
import hospital.service.ReportExportService;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * HAMS 3.0 Patient Management panel with ModernTable, context menu, and async data operations.
 */
public class PatientsPanel extends BasePanel {
    private static final DateTimeFormatter DOB_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final PatientDao patientDao = new PatientDao();
    private final AppointmentDao appointmentDao = new AppointmentDao();
    private final AuditLogDao auditDao = new AuditLogDao();

    private ModernTextField nameField, dobField, phoneField, emailField, addressField, emergencyField;
    private SearchField searchField;
    private ModernComboBox<String> genderCombo, bloodCombo;
    private ModernTable table;
    private Integer selectedPatientId = null;

    public PatientsPanel() {
        PageHeader header = new PageHeader(
                "Patient Management",
                "Register, update, search, and export patient profiles");

        searchField = new SearchField(18, "Search code, name, phone...");
        searchField.addActionListener(e -> search());
        ModernButton searchBtn = new ModernButton("Search", ModernButton.Variant.SECONDARY,
                AppIcons.of(AppIcons.Type.SEARCH, 14, Color.WHITE));
        searchBtn.addActionListener(e -> search());
        ModernButton exportBtn = new ModernButton("Export CSV", ModernButton.Variant.PRIMARY);
        exportBtn.addActionListener(e -> exportPatients());

        header.addAction(searchField);
        header.addAction(searchBtn);
        header.addAction(exportBtn);
        add(header, BorderLayout.NORTH);

        ModernCard formCard = new ModernCard(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 8, 4, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        nameField = new ModernTextField(16, "Patient full name");
        dobField = new ModernTextField(12, "yyyy-MM-dd");
        phoneField = new ModernTextField(12, "10-digit mobile");
        emailField = new ModernTextField(16, "Email address");
        addressField = new ModernTextField(18, "Residential address");
        emergencyField = new ModernTextField(14, "Emergency contact");
        genderCombo = new ModernComboBox<>(new String[]{"Male", "Female", "Other"});
        bloodCombo = new ModernComboBox<>(new String[]{"O+", "A+", "B+", "AB+", "O-", "A-", "B-", "AB-"});

        addPair(formCard, g, 0, "Full Name *", nameField, "DOB (yyyy-MM-dd)", dobField);
        addPair(formCard, g, 1, "Gender *", genderCombo, "Blood Group", bloodCombo);
        addPair(formCard, g, 2, "Phone (10 digits) *", phoneField, "Email", emailField);
        addPair(formCard, g, 3, "Address", addressField, "Emergency Contact", emergencyField);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        btns.setOpaque(false);
        ModernButton saveBtn = new ModernButton("Register Patient", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton updateBtn = new ModernButton("Update Selected", ModernButton.Variant.WARNING);
        ModernButton toggleBtn = new ModernButton("Toggle Active", ModernButton.Variant.DANGER);
        ModernButton historyBtn = new ModernButton("View History", ModernButton.Variant.SECONDARY);
        ModernButton clearBtn = new ModernButton("Clear", ModernButton.Variant.GHOST);

        saveBtn.addActionListener(e -> registerPatient());
        updateBtn.addActionListener(e -> updatePatient());
        toggleBtn.addActionListener(e -> toggleActive());
        historyBtn.addActionListener(e -> showHistory());
        clearBtn.addActionListener(e -> clearForm());

        btns.add(saveBtn);
        btns.add(updateBtn);
        btns.add(toggleBtn);
        btns.add(historyBtn);
        btns.add(clearBtn);
        g.gridx = 0; g.gridy = 4; g.gridwidth = 4;
        formCard.add(btns, g);

        table = new ModernTable(new String[]{
                "ID", "Code", "Full Name", "Age", "Gender", "Blood", "Phone", "Email", "Registered", "Active"
        }, 25, "No patients found", "Register a patient or clear search filter.");
        table.setColumnWidths(48, 66, 150, 48, 72, 58, 104, 160, 98, 86);

        JPopupMenu menu = new JPopupMenu();
        JMenuItem miHist = new JMenuItem("View Appointment History");
        JMenuItem miToggle = new JMenuItem("Toggle Active Status");
        miHist.addActionListener(e -> showHistory());
        miToggle.addActionListener(e -> toggleActive());
        menu.add(miHist);
        menu.add(miToggle);
        table.setContextMenu(menu);

        table.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getTable().getSelectedRow() >= 0) {
                Object val = table.getSelectedValueAt(0);
                if (val instanceof Integer) {
                    selectedPatientId = (Integer) val;
                    loadSelectedAsync(selectedPatientId);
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
        runAsync(() -> patientDao.findAll(false), this::populateTable);
    }

    private void search() {
        table.setLoading(true);
        String q = searchField.getText();
        runAsync(() -> patientDao.search(q), this::populateTable);
    }

    private void populateTable(List<Patient> list) {
        List<Object[]> rows = new ArrayList<>();
        for (Patient p : list) {
            rows.add(new Object[]{
                    p.getId(), p.getCode(), p.getFullName(), p.getAge(), p.getGender(),
                    p.getBloodGroup(), p.getPhone(), p.getEmail(), p.getRegistrationDate(), p.isActive()
            });
        }
        table.setRows(rows);
    }

    private void loadSelectedAsync(int id) {
        runAsync(() -> patientDao.findById(id), p -> {
            if (p == null) return;
            nameField.setText(p.getFullName());
            dobField.setText(p.getDateOfBirth() != null ? p.getDateOfBirth().format(DOB_FMT) : "");
            genderCombo.setSelectedItem(p.getGender());
            bloodCombo.setSelectedItem(p.getBloodGroup());
            phoneField.setText(p.getPhone());
            emailField.setText(p.getEmail());
            addressField.setText(p.getAddress());
            emergencyField.setText(p.getEmergencyContact());
        });
    }

    private void registerPatient() {
        String name = nameField.getText().trim();
        String phone = phoneField.getText().trim();
        if (name.isEmpty()) { JOptionPane.showMessageDialog(this, "Patient name is required."); return; }
        if (!AppointmentService.isValidPhone(phone)) {
            JOptionPane.showMessageDialog(this, "Phone must be 10 digits.");
            return;
        }
        LocalDate dob = parseDob();
        if (dob == null) return;

        runAsync(() -> {
            if (patientDao.findByNameAndPhone(name, phone) != null) {
                throw new IllegalStateException("A patient with the same name and phone already exists.");
            }
            Patient p = new Patient(0, null, name, dob, 0,
                    (String) genderCombo.getSelectedItem(), phone, emailField.getText().trim(),
                    addressField.getText().trim(), emergencyField.getText().trim(),
                    (String) bloodCombo.getSelectedItem(), LocalDate.now(), true);
            Patient saved = patientDao.save(p);
            auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                    "CREATE_PATIENT", "PATIENT", saved.getCode(), "Registered " + saved.getFullName());
            return saved;
        }, saved -> {
            JOptionPane.showMessageDialog(this, "Registered patient " + saved.getCode());
            clearForm();
            refreshData();
        });
    }

    private void updatePatient() {
        if (selectedPatientId == null) { JOptionPane.showMessageDialog(this, "Select a patient first."); return; }
        String name = nameField.getText().trim();
        String phone = phoneField.getText().trim();
        if (name.isEmpty() || !AppointmentService.isValidPhone(phone)) {
            JOptionPane.showMessageDialog(this, "Valid name and 10-digit phone required.");
            return;
        }
        LocalDate dob = parseDob();
        if (dob == null) return;

        runAsync(() -> {
            Patient p = patientDao.findById(selectedPatientId);
            if (p == null) throw new IllegalArgumentException("Patient not found");
            p.setFullName(name);
            p.setDateOfBirth(dob);
            p.setGender((String) genderCombo.getSelectedItem());
            p.setBloodGroup((String) bloodCombo.getSelectedItem());
            p.setPhone(phone);
            p.setEmail(emailField.getText().trim());
            p.setAddress(addressField.getText().trim());
            p.setEmergencyContact(emergencyField.getText().trim());
            patientDao.update(p);
            auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                    "UPDATE_PATIENT", "PATIENT", p.getCode(), "Updated profile for " + p.getFullName());
            return p;
        }, p -> {
            JOptionPane.showMessageDialog(this, "Updated " + p.getCode());
            refreshData();
        });
    }

    private void toggleActive() {
        if (selectedPatientId == null) return;
        int pid = selectedPatientId;
        runAsync(() -> {
            Patient p = patientDao.findById(pid);
            if (p != null) patientDao.setActive(p.getId(), !p.isActive());
            return null;
        }, v -> refreshData());
    }

    private void showHistory() {
        if (selectedPatientId == null) { JOptionPane.showMessageDialog(this, "Select a patient first."); return; }
        int pid = selectedPatientId;
        runAsync(() -> appointmentDao.findByPatientId(pid), appts -> {
            StringBuilder sb = new StringBuilder();
            if (appts.isEmpty()) sb.append("No appointments found.");
            else for (Appointment a : appts) sb.append(a).append("\n");
            JTextArea ta = new JTextArea(sb.toString(), 14, 60);
            ta.setEditable(false);
            ta.setFont(DesignTokens.FONT_MONO);
            JOptionPane.showMessageDialog(this, new JScrollPane(ta), "Patient Appointment History", JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private void exportPatients() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("patients_export.csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        runAsync(() -> {
            List<Patient> list = patientDao.findAll(false);
            List<String> headers = Arrays.asList("Code", "Name", "Age", "Gender", "Blood", "Phone", "Email", "Registered");
            List<List<String>> rows = new ArrayList<>();
            for (Patient p : list) {
                rows.add(Arrays.asList(p.getCode(), p.getFullName(), String.valueOf(p.getAge()),
                        p.getGender(), p.getBloodGroup(), p.getPhone(), p.getEmail(),
                        String.valueOf(p.getRegistrationDate())));
            }
            try {
                return ReportExportService.forFormat("CSV").exportTable("Patients", "HAMS 3.0", headers, rows, file);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, f -> JOptionPane.showMessageDialog(this, "Exported to " + f.getAbsolutePath()));
    }

    private LocalDate parseDob() {
        String s = dobField.getText().trim();
        if (s.isEmpty()) return LocalDate.of(1995, 1, 1);
        try {
            LocalDate d = LocalDate.parse(s, DOB_FMT);
            if (d.isAfter(LocalDate.now())) {
                JOptionPane.showMessageDialog(this, "Date of birth cannot be in the future.");
                return null;
            }
            return d;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Use yyyy-MM-dd format for DOB (e.g. 1995-08-20).");
            return null;
        }
    }

    private void clearForm() {
        selectedPatientId = null;
        nameField.setText("");
        dobField.setText("");
        phoneField.setText("");
        emailField.setText("");
        addressField.setText("");
        emergencyField.setText("");
        table.getTable().clearSelection();
    }

    private void addPair(JPanel p, GridBagConstraints g, int row, String l1, JComponent c1, String l2, JComponent c2) {
        g.gridy = row;
        JLabel lbl1 = new JLabel(l1); lbl1.setFont(DesignTokens.FONT_BODY_BOLD); lbl1.setForeground(DesignTokens.textSecondary());
        JLabel lbl2 = new JLabel(l2); lbl2.setFont(DesignTokens.FONT_BODY_BOLD); lbl2.setForeground(DesignTokens.textSecondary());
        g.gridx = 0; g.weightx = 0; p.add(lbl1, g);
        g.gridx = 1; g.weightx = 1; p.add(c1, g);
        g.gridx = 2; g.weightx = 0; p.add(lbl2, g);
        g.gridx = 3; g.weightx = 1; p.add(c2, g);
    }
}
