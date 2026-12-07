package hospital.ui.panels;

import hospital.dao.*;
import hospital.model.*;
import hospital.security.SessionManager;
import hospital.service.ReportExportService;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * HAMS 3.0 Prescriptions module with PDF export (seed data labeled DEMONSTRATION DATA).
 */
public class PrescriptionsPanel extends BasePanel {
    private final ClinicalDao clinicalDao = new ClinicalDao();
    private final PatientDao patientDao = new PatientDao();
    private final DoctorDao doctorDao = new DoctorDao();
    private final AuditLogDao auditDao = new AuditLogDao();

    private ModernTable table;
    private JTextArea itemsPreview;
    private List<Prescription> currentList = new ArrayList<>();

    public PrescriptionsPanel() {
        PageHeader header = new PageHeader(
                "Prescriptions (DEMONSTRATION DATA)",
                "View, create, and export sample medication prescriptions to PDF");

        ModernButton createBtn = new ModernButton("Create Prescription", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton pdfBtn = new ModernButton("Export PDF", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.PRESCRIPTION, 14, Color.WHITE));
        createBtn.addActionListener(e -> createPrescriptionDialog());
        pdfBtn.addActionListener(e -> exportSelectedPdf());
        header.addAction(createBtn);
        header.addAction(pdfBtn);
        add(header, BorderLayout.NORTH);

        table = new ModernTable(new String[]{
                "Rx Code", "Date", "Patient", "Doctor", "Status", "Demo Data", "Notes"
        }, 25, "No prescriptions", "Create a prescription above.");
        table.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int r = table.getSelectedModelRow();
                if (r >= 0) showItems(r);
            }
        });

        ModernCard previewCard = new ModernCard(new BorderLayout(0, 6));
        JLabel pTitle = new JLabel("Medication Line Items");
        pTitle.setFont(DesignTokens.FONT_H3);
        pTitle.setForeground(DesignTokens.textMain());
        itemsPreview = new JTextArea(6, 40);
        itemsPreview.setEditable(false);
        itemsPreview.setFont(DesignTokens.FONT_MONO);
        previewCard.add(pTitle, BorderLayout.NORTH);
        previewCard.add(new JScrollPane(itemsPreview), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, table, previewCard);
        split.setResizeWeight(0.68);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(() -> clinicalDao.findPrescriptions(null, null), list -> {
            currentList = list;
            List<Object[]> rows = new ArrayList<>();
            for (Prescription rx : list) {
                rows.add(new Object[]{
                        rx.getPrescriptionCode(), rx.getPrescriptionDate(), rx.getPatientName(),
                        rx.getDoctorName(), rx.getStatus(), rx.isDemo() ? "DEMO" : "USER", rx.getNotes()
                });
            }
            table.setRows(rows);
            if (!list.isEmpty()) {
                table.getTable().setRowSelectionInterval(0, 0);
                showItems(0);
            } else {
                itemsPreview.setText("");
            }
        });
    }

    private void showItems(int row) {
        if (row < 0 || row >= currentList.size()) return;
        Prescription rx = currentList.get(row);
        StringBuilder sb = new StringBuilder();
        sb.append("Prescription: ").append(rx.getPrescriptionCode())
          .append(" | Patient: ").append(rx.getPatientName())
          .append(" | Doctor: ").append(rx.getDoctorName()).append("\n");
        sb.append("--------------------------------------------------------------------------\n");
        for (PrescriptionItem item : rx.getItems()) {
            sb.append(String.format("• %-22s | %-10s | %-14s | %-8s | %s%n",
                    item.getMedicationName(), item.getDosage(), item.getFrequency(),
                    item.getDuration(), item.getInstructions()));
        }
        itemsPreview.setText(sb.toString());
    }

    private void createPrescriptionDialog() {
        runAsync(() -> new Object[]{patientDao.findAll(true), doctorDao.findAll(true)}, data -> {
            @SuppressWarnings("unchecked")
            List<Patient> patients = (List<Patient>) data[0];
            @SuppressWarnings("unchecked")
            List<Doctor> doctors = (List<Doctor>) data[1];
            if (patients.isEmpty() || doctors.isEmpty()) return;

            ModernComboBox<Patient> pBox = new ModernComboBox<>(patients.toArray(new Patient[0]));
            ModernComboBox<Doctor> dBox = new ModernComboBox<>(doctors.toArray(new Doctor[0]));
            ModernTextField medF = new ModernTextField("Paracetamol 500mg", 16);
            ModernTextField dosF = new ModernTextField("1 tablet", 12);
            ModernTextField freqF = new ModernTextField("Twice daily", 14);
            ModernTextField durF = new ModernTextField("5 days", 10);
            ModernTextField instF = new ModernTextField("After meals", 16);

            JPanel p = new JPanel(new GridLayout(7, 2, 8, 8));
            p.add(new JLabel("Patient:")); p.add(pBox);
            p.add(new JLabel("Doctor:")); p.add(dBox);
            p.add(new JLabel("Medication (Demo):")); p.add(medF);
            p.add(new JLabel("Dosage:")); p.add(dosF);
            p.add(new JLabel("Frequency:")); p.add(freqF);
            p.add(new JLabel("Duration:")); p.add(durF);
            p.add(new JLabel("Instructions:")); p.add(instF);

            if (new ModernDialog(this, "Create Prescription", p, "Save Rx", "Cancel").showDialog()) {
                Patient pat = (Patient) pBox.getSelectedItem();
                Doctor doc = (Doctor) dBox.getSelectedItem();
                Prescription rx = new Prescription();
                rx.setPatientId(pat.getId());
                rx.setDoctorId(doc.getId());
                rx.setPrescriptionDate(LocalDate.now());
                rx.setStatus("FINALIZED");
                rx.setNotes("DEMONSTRATION DATA");
                rx.setDemo(true);
                rx.getItems().add(new PrescriptionItem(
                        medF.getText().trim(), dosF.getText().trim(),
                        freqF.getText().trim(), durF.getText().trim(), instF.getText().trim()));

                runAsync(() -> {
                    Prescription saved = clinicalDao.savePrescription(rx);
                    auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                            "CREATE_PRESCRIPTION", "PRESCRIPTION", saved.getPrescriptionCode(),
                            "Created prescription for " + pat.getFullName());
                    return saved;
                }, saved -> refreshData());
            }
        });
    }

    private void exportSelectedPdf() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= currentList.size()) {
            JOptionPane.showMessageDialog(this, "Select a prescription first.");
            return;
        }
        Prescription rx = currentList.get(row);
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(rx.getPrescriptionCode() + ".pdf"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();

        runAsync(() -> {
            List<String> headers = Arrays.asList("Medication", "Dosage", "Frequency", "Duration", "Instructions");
            List<List<String>> rows = new ArrayList<>();
            for (PrescriptionItem item : rx.getItems()) {
                rows.add(Arrays.asList(item.getMedicationName(), item.getDosage(),
                        item.getFrequency(), item.getDuration(), item.getInstructions()));
            }
            try {
                return ReportExportService.forFormat("PDF").exportTable(
                        "Prescription " + rx.getPrescriptionCode() + " (DEMONSTRATION DATA)",
                        "Patient: " + rx.getPatientName() + " | Doctor: " + rx.getDoctorName() + " | Date: " + rx.getPrescriptionDate(),
                        headers, rows, file);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, f -> JOptionPane.showMessageDialog(this, "Exported PDF to " + f.getAbsolutePath()));
    }
}
