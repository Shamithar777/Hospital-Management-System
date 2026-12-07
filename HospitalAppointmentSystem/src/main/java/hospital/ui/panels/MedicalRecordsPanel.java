package hospital.ui.panels;

import hospital.dao.*;
import hospital.model.*;
import hospital.model.enums.RoleType;
import hospital.security.SessionManager;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Electronic Medical Records & Consultations module (administrative/educational demonstration).
 */
public class MedicalRecordsPanel extends BasePanel {
    private final PatientDao patientDao = new PatientDao();
    private final DoctorDao doctorDao = new DoctorDao();
    private final ClinicalDao clinicalDao = new ClinicalDao();
    private final AuditLogDao auditDao = new AuditLogDao();

    private ModernComboBox<Patient> patientCombo;
    private ModernTextField bloodField, chronicField, familyField;
    private JTextArea notesArea;
    private ModernTable allergyTable, consultTable;

    public MedicalRecordsPanel() {
        PageHeader header = new PageHeader(
                "Medical Records & Consultations",
                "Administrative & educational demonstration — all record accesses are audited");

        patientCombo = new ModernComboBox<>();
        ModernButton loadBtn = new ModernButton("Load Record", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.RECORDS, 14, Color.WHITE));
        loadBtn.addActionListener(e -> loadPatientRecord());
        header.addAction(new JLabel("Patient:"));
        header.addAction(patientCombo);
        header.addAction(loadBtn);
        add(header, BorderLayout.NORTH);

        if (SessionManager.hasRole(RoleType.RECEPTIONIST)) {
            add(new EmptyStatePanel("Access Restricted",
                    "Receptionists are not authorized to view confidential clinical notes."), BorderLayout.CENTER);
            return;
        }

        ModernCard profileCard = new ModernCard(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 8, 4, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        bloodField = new ModernTextField(8, "Blood group");
        chronicField = new ModernTextField(20, "Chronic conditions");
        familyField = new ModernTextField(20, "Family history");
        notesArea = new JTextArea(2, 24);
        notesArea.setFont(DesignTokens.FONT_BODY);

        g.gridy = 0; g.gridx = 0; profileCard.add(lbl("Blood Group"), g);
        g.gridx = 1; g.weightx = 1; profileCard.add(bloodField, g);
        g.gridx = 2; g.weightx = 0; profileCard.add(lbl("Chronic Conditions"), g);
        g.gridx = 3; g.weightx = 1; profileCard.add(chronicField, g);

        g.gridy = 1; g.gridx = 0; g.weightx = 0; profileCard.add(lbl("Family History"), g);
        g.gridx = 1; g.weightx = 1; profileCard.add(familyField, g);
        g.gridx = 2; g.weightx = 0; profileCard.add(lbl("Clinical Notes"), g);
        g.gridx = 3; g.weightx = 1; profileCard.add(new JScrollPane(notesArea), g);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        btns.setOpaque(false);
        ModernButton saveProfileBtn = new ModernButton("Save Profile", ModernButton.Variant.SUCCESS);
        ModernButton addAllergyBtn = new ModernButton("Add Allergy", ModernButton.Variant.WARNING);
        ModernButton addConsultBtn = new ModernButton("New Consultation", ModernButton.Variant.SECONDARY);
        saveProfileBtn.addActionListener(e -> saveProfile());
        addAllergyBtn.addActionListener(e -> addAllergyDialog());
        addConsultBtn.addActionListener(e -> addConsultationDialog());
        btns.add(saveProfileBtn);
        btns.add(addAllergyBtn);
        btns.add(addConsultBtn);
        g.gridy = 2; g.gridx = 0; g.gridwidth = 4;
        profileCard.add(btns, g);

        allergyTable = new ModernTable(new String[]{"Allergen", "Severity", "Reaction"}, 15,
                "No allergies recorded", "Add known allergies for this patient.");
        consultTable = new ModernTable(new String[]{
                "Code", "Date", "Doctor", "Symptoms", "Diagnosis", "Treatment Plan", "Follow-up"
        }, 15, "No consultations recorded", "Record a consultation using the button above.");

        JPanel tables = new JPanel(new GridLayout(1, 2, 12, 0));
        tables.setOpaque(false);
        tables.add(allergyTable);
        tables.add(consultTable);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(profileCard, BorderLayout.NORTH);
        center.add(tables, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    private JLabel lbl(String t) {
        JLabel l = new JLabel(t);
        l.setFont(DesignTokens.FONT_BODY_BOLD);
        l.setForeground(DesignTokens.textSecondary());
        return l;
    }

    @Override
    public void refreshData() {
        if (SessionManager.hasRole(RoleType.RECEPTIONIST)) return;
        runAsync(() -> patientDao.findAll(true), list -> {
            patientCombo.removeAllItems();
            for (Patient p : list) patientCombo.addItem(p);
            if (!list.isEmpty()) loadPatientRecord();
        });
    }

    private void loadPatientRecord() {
        Patient p = (Patient) patientCombo.getSelectedItem();
        if (p == null) return;
        allergyTable.setLoading(true);
        consultTable.setLoading(true);
        runAsync(() -> {
            auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                    "ACCESS_MEDICAL_RECORD", "PATIENT", p.getCode(),
                    "Accessed medical record for " + p.getFullName());
            MedicalRecord mr = clinicalDao.getOrCreateMedicalRecord(p.getId(), p.getBloodGroup());
            List<Consultation> cons = clinicalDao.findConsultations(p.getId(), null);
            return new Object[]{mr, cons};
        }, res -> {
            MedicalRecord mr = (MedicalRecord) res[0];
            @SuppressWarnings("unchecked")
            List<Consultation> cons = (List<Consultation>) res[1];
            bloodField.setText(mr.getBloodGroup());
            chronicField.setText(mr.getChronicConditions());
            familyField.setText(mr.getFamilyHistory());
            notesArea.setText(mr.getNotes());

            List<Object[]> aRows = new ArrayList<>();
            for (Allergy a : mr.getAllergies()) {
                aRows.add(new Object[]{a.getAllergen(), a.getSeverity(), a.getReaction()});
            }
            allergyTable.setRows(aRows);

            List<Object[]> cRows = new ArrayList<>();
            for (Consultation c : cons) {
                cRows.add(new Object[]{
                        c.getConsultationCode(), c.getConsultationDate(), c.getDoctorName(),
                        c.getSymptoms(), c.getDiagnosis(), c.getTreatmentPlan(), c.getFollowUpDate()
                });
            }
            consultTable.setRows(cRows);
        });
    }

    private void saveProfile() {
        Patient p = (Patient) patientCombo.getSelectedItem();
        if (p == null) return;
        MedicalRecord mr = new MedicalRecord();
        mr.setPatientId(p.getId());
        mr.setBloodGroup(bloodField.getText().trim());
        mr.setChronicConditions(chronicField.getText().trim());
        mr.setFamilyHistory(familyField.getText().trim());
        mr.setNotes(notesArea.getText().trim());
        runAsync(() -> { clinicalDao.updateMedicalRecord(mr); return null; },
                v -> JOptionPane.showMessageDialog(this, "Medical profile saved."));
    }

    private void addAllergyDialog() {
        Patient p = (Patient) patientCombo.getSelectedItem();
        if (p == null) return;
        ModernTextField allergenF = new ModernTextField(16, "Allergen name");
        ModernComboBox<String> sevBox = new ModernComboBox<>(new String[]{"MILD", "MODERATE", "SEVERE"});
        ModernTextField reactF = new ModernTextField(16, "Observed reaction");
        JPanel panel = new JPanel(new GridLayout(3, 2, 8, 8));
        panel.add(new JLabel("Allergen:")); panel.add(allergenF);
        panel.add(new JLabel("Severity:")); panel.add(sevBox);
        panel.add(new JLabel("Reaction:")); panel.add(reactF);
        if (new ModernDialog(this, "Add Allergy", panel, "Save", "Cancel").showDialog()) {
            Allergy a = new Allergy(p.getId(), allergenF.getText().trim(),
                    (String) sevBox.getSelectedItem(), reactF.getText().trim());
            runAsync(() -> { clinicalDao.addAllergy(a); return null; }, v -> loadPatientRecord());
        }
    }

    private void addConsultationDialog() {
        Patient p = (Patient) patientCombo.getSelectedItem();
        if (p == null) return;
        runAsync(() -> doctorDao.findAll(true), docs -> {
            if (docs.isEmpty()) return;
            ModernComboBox<Doctor> dBox = new ModernComboBox<>(docs.toArray(new Doctor[0]));
            ModernTextField symF = new ModernTextField(18, "Symptoms");
            ModernTextField diagF = new ModernTextField(18, "Diagnosis (Demo)");
            ModernTextField planF = new ModernTextField(18, "Treatment plan");
            ModernTextField notesF = new ModernTextField(18, "Doctor notes");
            JPanel panel = new JPanel(new GridLayout(5, 2, 8, 8));
            panel.add(new JLabel("Doctor:")); panel.add(dBox);
            panel.add(new JLabel("Symptoms:")); panel.add(symF);
            panel.add(new JLabel("Diagnosis (Demo):")); panel.add(diagF);
            panel.add(new JLabel("Treatment Plan:")); panel.add(planF);
            panel.add(new JLabel("Doctor Notes:")); panel.add(notesF);

            if (new ModernDialog(this, "Record Consultation", panel, "Save", "Cancel").showDialog()) {
                Doctor doc = (Doctor) dBox.getSelectedItem();
                Consultation c = new Consultation();
                c.setPatientId(p.getId());
                c.setDoctorId(doc.getId());
                c.setConsultationDate(LocalDate.now());
                c.setSymptoms(symF.getText().trim());
                c.setDiagnosis(diagF.getText().trim());
                c.setTreatmentPlan(planF.getText().trim());
                c.setDoctorNotes(notesF.getText().trim());
                c.setFollowUpDate(LocalDate.now().plusDays(7));
                runAsync(() -> clinicalDao.saveConsultation(c), saved -> loadPatientRecord());
            }
        });
    }
}
