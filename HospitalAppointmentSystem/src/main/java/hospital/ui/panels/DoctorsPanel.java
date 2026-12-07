package hospital.ui.panels;

import hospital.dao.AppointmentDao;
import hospital.dao.DepartmentDao;
import hospital.dao.DoctorDao;
import hospital.model.Appointment;
import hospital.model.Department;
import hospital.model.Doctor;
import hospital.model.DoctorLeave;
import hospital.model.enums.LeaveStatus;
import hospital.security.SessionManager;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Doctor Administration & Leave Management module.
 */
public class DoctorsPanel extends BasePanel {
    private final DoctorDao doctorDao = new DoctorDao();
    private final DepartmentDao departmentDao = new DepartmentDao();
    private final AppointmentDao appointmentDao = new AppointmentDao();

    private ModernTextField nameField, specField, qualField, phoneField, emailField, feeField, expField;
    private ModernComboBox<Department> deptCombo;
    private ModernComboBox<String> availCombo;
    private ModernTable docTable, leaveTable;
    private Integer selectedDoctorId = null;

    public DoctorsPanel() {
        PageHeader header = new PageHeader(
                "Doctor Administration & Leave",
                "Manage specialists, consultation fees, availability, and leave impact");
        ModernButton refreshBtn = new ModernButton("Refresh", ModernButton.Variant.GHOST,
                AppIcons.themed(AppIcons.Type.REFRESH, 14));
        refreshBtn.addActionListener(e -> refreshData());
        header.addAction(refreshBtn);
        add(header, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(DesignTokens.FONT_BODY_BOLD);
        tabs.addTab("Doctors Directory", buildDoctorsTab());
        tabs.addTab("Leave & Schedule Impact", buildLeavesTab());
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildDoctorsTab() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        ModernCard form = new ModernCard(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 8, 4, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        nameField = new ModernTextField(15, "Dr. Full Name");
        specField = new ModernTextField(15, "Specialization");
        qualField = new ModernTextField(12, "e.g. MBBS, MD");
        phoneField = new ModernTextField(12, "Phone");
        emailField = new ModernTextField(15, "Email");
        feeField = new ModernTextField("600.00", 8);
        expField = new ModernTextField("5", 6);
        deptCombo = new ModernComboBox<>();
        availCombo = new ModernComboBox<>(new String[]{"AVAILABLE", "IN_SURGERY", "ON_LEAVE", "OFF_DUTY"});

        addPair(form, g, 0, "Full Name *", nameField, "Department *", deptCombo);
        addPair(form, g, 1, "Specialization *", specField, "Qualification", qualField);
        addPair(form, g, 2, "Phone", phoneField, "Email", emailField);
        addPair(form, g, 3, "Fee (INR)", feeField, "Experience (yrs)", expField);
        addPair(form, g, 4, "Availability", availCombo, "", new JLabel());

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        btns.setOpaque(false);
        ModernButton addBtn = new ModernButton("Add Doctor", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton updBtn = new ModernButton("Update Doctor", ModernButton.Variant.WARNING);
        ModernButton clearBtn = new ModernButton("Clear", ModernButton.Variant.GHOST);
        addBtn.addActionListener(e -> addDoctor());
        updBtn.addActionListener(e -> updateDoctor());
        clearBtn.addActionListener(e -> { selectedDoctorId = null; nameField.setText(""); docTable.getTable().clearSelection(); });
        btns.add(addBtn); btns.add(updBtn); btns.add(clearBtn);
        g.gridx = 0; g.gridy = 5; g.gridwidth = 4;
        form.add(btns, g);

        docTable = new ModernTable(new String[]{
                "ID", "Code", "Name", "Department", "Specialization", "Fee", "Status", "Active"
        }, 25, "No doctors found", "Add a doctor to get started.");
        docTable.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && docTable.getTable().getSelectedRow() >= 0) {
                Object v = docTable.getSelectedValueAt(0);
                if (v instanceof Integer) {
                    selectedDoctorId = (Integer) v;
                    loadDoctorAsync(selectedDoctorId);
                }
            }
        });

        p.add(form, BorderLayout.NORTH);
        p.add(docTable, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildLeavesTab() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bar.setOpaque(false);
        ModernButton reqBtn = new ModernButton("Request Leave", ModernButton.Variant.PRIMARY);
        ModernButton appBtn = new ModernButton("Approve Selected", ModernButton.Variant.SUCCESS);
        ModernButton rejBtn = new ModernButton("Reject Selected", ModernButton.Variant.DANGER);

        reqBtn.addActionListener(e -> requestLeaveDialog());
        appBtn.addActionListener(e -> processLeave(LeaveStatus.APPROVED));
        rejBtn.addActionListener(e -> processLeave(LeaveStatus.REJECTED));
        bar.add(reqBtn); bar.add(appBtn); bar.add(rejBtn);

        leaveTable = new ModernTable(new String[]{
                "Leave ID", "Doctor ID", "Doctor", "Start Date", "End Date", "Reason", "Status"
        }, 25, "No leave requests", "Use 'Request Leave' to file doctor leave.");

        p.add(bar, BorderLayout.NORTH);
        p.add(leaveTable, BorderLayout.CENTER);
        return p;
    }

    @Override
    public void refreshData() {
        docTable.setLoading(true);
        leaveTable.setLoading(true);
        runAsync(() -> {
            Payload p = new Payload();
            p.depts = departmentDao.findAll(true);
            p.doctors = doctorDao.findAll(false);
            p.leaves = doctorDao.getLeaves(null);
            return p;
        }, p -> {
            deptCombo.removeAllItems();
            for (Department d : p.depts) deptCombo.addItem(d);

            List<Object[]> docRows = new ArrayList<>();
            for (Doctor d : p.doctors) {
                docRows.add(new Object[]{
                        d.getId(), d.getCode(), d.getFullName(), d.getDepartmentName(),
                        d.getSpecialization(), d.getConsultationFee(), d.getAvailabilityStatus(), d.isActive()
                });
            }
            docTable.setRows(docRows);

            List<Object[]> leaveRows = new ArrayList<>();
            for (DoctorLeave l : p.leaves) {
                leaveRows.add(new Object[]{
                        l.getLeaveId(), l.getDoctorId(), l.getDoctorName(),
                        l.getStartDate(), l.getEndDate(), l.getReason(), l.getStatus()
                });
            }
            leaveTable.setRows(leaveRows);
        });
    }

    private void loadDoctorAsync(int id) {
        runAsync(() -> doctorDao.findById(id), d -> {
            if (d == null) return;
            nameField.setText(d.getFullName());
            specField.setText(d.getSpecialization());
            qualField.setText(d.getQualification());
            phoneField.setText(d.getPhone());
            emailField.setText(d.getEmail());
            feeField.setText(d.getConsultationFee().toString());
            expField.setText(String.valueOf(d.getExperienceYears()));
            availCombo.setSelectedItem(d.getAvailabilityStatus());
            for (int i = 0; i < deptCombo.getItemCount(); i++) {
                if (deptCombo.getItemAt(i).getDepartmentId() == d.getDepartmentId()) {
                    deptCombo.setSelectedIndex(i);
                    break;
                }
            }
        });
    }

    private void addDoctor() {
        Department dept = (Department) deptCombo.getSelectedItem();
        if (dept == null || nameField.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Doctor name and department required.");
            return;
        }
        Doctor d = new Doctor();
        d.setFullName(nameField.getText().trim());
        d.setSpecialization(specField.getText().trim());
        d.setQualification(qualField.getText().trim());
        d.setDepartmentId(dept.getDepartmentId());
        d.setPhone(phoneField.getText().trim());
        d.setEmail(emailField.getText().trim());
        d.setConsultationFee(new BigDecimal(feeField.getText().trim()));
        d.setExperienceYears(Integer.parseInt(expField.getText().trim()));
        d.setAvailabilityStatus((String) availCombo.getSelectedItem());
        d.setJoiningDate(LocalDate.now());
        d.setActive(true);
        runAsync(() -> doctorDao.save(d), saved -> {
            JOptionPane.showMessageDialog(this, "Added " + saved.getFullName());
            refreshData();
        });
    }

    private void updateDoctor() {
        if (selectedDoctorId == null) return;
        Department dept = (Department) deptCombo.getSelectedItem();
        if (dept == null) return;
        int docId = selectedDoctorId;
        runAsync(() -> {
            Doctor d = doctorDao.findById(docId);
            if (d == null) return null;
            d.setFullName(nameField.getText().trim());
            d.setSpecialization(specField.getText().trim());
            d.setQualification(qualField.getText().trim());
            d.setDepartmentId(dept.getDepartmentId());
            d.setPhone(phoneField.getText().trim());
            d.setEmail(emailField.getText().trim());
            d.setConsultationFee(new BigDecimal(feeField.getText().trim()));
            d.setExperienceYears(Integer.parseInt(expField.getText().trim()));
            d.setAvailabilityStatus((String) availCombo.getSelectedItem());
            doctorDao.update(d);
            return null;
        }, v -> refreshData());
    }

    private void requestLeaveDialog() {
        runAsync(() -> doctorDao.findAll(true), docs -> {
            if (docs.isEmpty()) return;
            ModernComboBox<Doctor> dBox = new ModernComboBox<>(docs.toArray(new Doctor[0]));
            ModernTextField startF = new ModernTextField(LocalDate.now().plusDays(1).toString(), 12);
            ModernTextField endF = new ModernTextField(LocalDate.now().plusDays(1).toString(), 12);
            ModernTextField reasonF = new ModernTextField("Personal leave", 16);
            JPanel p = new JPanel(new GridLayout(4, 2, 8, 8));
            p.add(new JLabel("Doctor:")); p.add(dBox);
            p.add(new JLabel("Start (yyyy-MM-dd):")); p.add(startF);
            p.add(new JLabel("End (yyyy-MM-dd):")); p.add(endF);
            p.add(new JLabel("Reason:")); p.add(reasonF);

            if (new ModernDialog(this, "Request Doctor Leave", p, "Submit", "Cancel").showDialog()) {
                Doctor doc = (Doctor) dBox.getSelectedItem();
                DoctorLeave l = new DoctorLeave();
                l.setDoctorId(doc.getId());
                l.setStartDate(LocalDate.parse(startF.getText().trim()));
                l.setEndDate(LocalDate.parse(endF.getText().trim()));
                l.setReason(reasonF.getText().trim());
                l.setStatus(LeaveStatus.PENDING);
                runAsync(() -> doctorDao.saveLeave(l), saved -> refreshData());
            }
        });
    }

    private void processLeave(LeaveStatus status) {
        int row = leaveTable.getSelectedModelRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select a leave request first."); return; }
        int leaveId = (Integer) leaveTable.getModel().getValueAt(row, 0);
        int docId = (Integer) leaveTable.getModel().getValueAt(row, 1);
        LocalDate start = (LocalDate) leaveTable.getModel().getValueAt(row, 3);
        LocalDate end = (LocalDate) leaveTable.getModel().getValueAt(row, 4);

        runAsync(() -> {
            Integer uid = SessionManager.getCurrentUserId();
            doctorDao.updateLeaveStatus(leaveId, status, uid != null ? uid : 1);
            StringBuilder impacted = new StringBuilder();
            if (status == LeaveStatus.APPROVED) {
                for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                    List<Appointment> appts = appointmentDao.findByDoctorAndDate(docId, d);
                    for (Appointment a : appts) {
                        if (!a.getStatus().releasesSlot()) {
                            impacted.append(a.getAppointmentId()).append(" - ")
                                    .append(a.getPatientName()).append(" (").append(a.getDate())
                                    .append(" ").append(a.getTimeSlot()).append(")\n");
                        }
                    }
                }
            }
            return impacted.toString();
        }, impacted -> {
            refreshData();
            if (!impacted.isEmpty()) {
                JTextArea ta = new JTextArea("Leave approved. The following appointments are affected "
                        + "(not auto-changed — please coordinate rescheduling):\n\n" + impacted, 10, 52);
                ta.setEditable(false);
                JOptionPane.showMessageDialog(this, new JScrollPane(ta), "Affected Appointments", JOptionPane.WARNING_MESSAGE);
            }
        });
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

    private static class Payload {
        List<Department> depts;
        List<Doctor> doctors;
        List<DoctorLeave> leaves;
    }
}
