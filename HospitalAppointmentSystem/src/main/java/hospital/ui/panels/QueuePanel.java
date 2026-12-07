package hospital.ui.panels;

import hospital.dao.DoctorDao;
import hospital.dao.PatientDao;
import hospital.dao.QueueDao;
import hospital.model.Doctor;
import hospital.model.Patient;
import hospital.model.QueueToken;
import hospital.model.enums.QueueStatus;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Queue & Token Management module with live Waiting Area Display.
 */
public class QueuePanel extends BasePanel {
    private final QueueDao queueDao = new QueueDao();
    private final PatientDao patientDao = new PatientDao();
    private final DoctorDao doctorDao = new DoctorDao();

    private JLabel currentTokenBanner;
    private ModernTable table;

    public QueuePanel() {
        PageHeader header = new PageHeader(
                "Queue & Token Management",
                "Issue tokens, manage active consultations, and display the waiting board");

        ModernButton issueBtn = new ModernButton("Walk-in Token", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton callBtn = new ModernButton("Call Next", ModernButton.Variant.SECONDARY);
        ModernButton startBtn = new ModernButton("Start Consult", ModernButton.Variant.PRIMARY);
        ModernButton doneBtn = new ModernButton("Complete", ModernButton.Variant.SUCCESS);
        ModernButton skipBtn = new ModernButton("Skip", ModernButton.Variant.DANGER);
        ModernButton displayBtn = new ModernButton("Waiting Board", ModernButton.Variant.GHOST,
                AppIcons.themed(AppIcons.Type.QUEUE, 14));

        issueBtn.addActionListener(e -> issueWalkInToken());
        callBtn.addActionListener(e -> updateSelectedStatus(QueueStatus.CALLED));
        startBtn.addActionListener(e -> updateSelectedStatus(QueueStatus.IN_CONSULTATION));
        doneBtn.addActionListener(e -> updateSelectedStatus(QueueStatus.COMPLETED));
        skipBtn.addActionListener(e -> updateSelectedStatus(QueueStatus.SKIPPED));
        displayBtn.addActionListener(e -> openWaitingDisplay());

        header.addAction(issueBtn);
        header.addAction(callBtn);
        header.addAction(startBtn);
        header.addAction(doneBtn);
        header.addAction(skipBtn);
        header.addAction(displayBtn);
        add(header, BorderLayout.NORTH);

        ModernCard bannerCard = new ModernCard(new BorderLayout());
        bannerCard.setAccentStripe(DesignTokens.primary());
        currentTokenBanner = new JLabel("NOW SERVING: --", SwingConstants.CENTER);
        currentTokenBanner.setFont(DesignTokens.FONT_HERO);
        currentTokenBanner.setForeground(DesignTokens.primary());
        bannerCard.add(currentTokenBanner, BorderLayout.CENTER);

        table = new ModernTable(new String[]{
                "Token ID", "Token #", "Patient", "Doctor", "Department", "Priority", "Est. Wait (m)", "Status"
        }, 25, "No queue tokens today", "Check in an appointment or issue a walk-in token.");

        JPopupMenu menu = new JPopupMenu();
        JMenuItem miCall = new JMenuItem("Call Next");
        JMenuItem miStart = new JMenuItem("Start Consultation");
        JMenuItem miDone = new JMenuItem("Complete");
        JMenuItem miSkip = new JMenuItem("Skip / No-Show");
        miCall.addActionListener(e -> updateSelectedStatus(QueueStatus.CALLED));
        miStart.addActionListener(e -> updateSelectedStatus(QueueStatus.IN_CONSULTATION));
        miDone.addActionListener(e -> updateSelectedStatus(QueueStatus.COMPLETED));
        miSkip.addActionListener(e -> updateSelectedStatus(QueueStatus.SKIPPED));
        menu.add(miCall); menu.add(miStart); menu.add(miDone); menu.add(miSkip);
        table.setContextMenu(menu);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(bannerCard, BorderLayout.NORTH);
        center.add(table, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(() -> queueDao.findByDate(LocalDate.now()), list -> {
            List<Object[]> rows = new ArrayList<>();
            String nowServing = "--";
            for (QueueToken q : list) {
                rows.add(new Object[]{
                        q.getTokenId(), q.getTokenNumber(), q.getPatientName(),
                        q.getDoctorName(), q.getDepartmentName(), q.getPriority(),
                        q.getEstimatedWaitMins(), q.getStatus()
                });
                if (q.getStatus() == QueueStatus.CALLED || q.getStatus() == QueueStatus.IN_CONSULTATION) {
                    nowServing = q.getTokenNumber() + "  •  " + q.getPatientName() + "  →  " + q.getDoctorName();
                }
            }
            table.setRows(rows);
            currentTokenBanner.setText("NOW SERVING: " + nowServing);
        });
    }

    private void updateSelectedStatus(QueueStatus status) {
        Object idObj = table.getSelectedValueAt(0);
        if (!(idObj instanceof Integer)) {
            JOptionPane.showMessageDialog(this, "Select a queue token row first.");
            return;
        }
        int tokenId = (Integer) idObj;
        runAsync(() -> { queueDao.updateStatus(tokenId, status); return null; }, v -> refreshData());
    }

    private void issueWalkInToken() {
        runAsync(() -> new Object[]{patientDao.findAll(true), doctorDao.findAll(true)}, data -> {
            @SuppressWarnings("unchecked")
            List<Patient> patients = (List<Patient>) data[0];
            @SuppressWarnings("unchecked")
            List<Doctor> doctors = (List<Doctor>) data[1];
            if (patients.isEmpty() || doctors.isEmpty()) return;

            ModernComboBox<Patient> pBox = new ModernComboBox<>(patients.toArray(new Patient[0]));
            ModernComboBox<Doctor> dBox = new ModernComboBox<>(doctors.toArray(new Doctor[0]));
            ModernComboBox<String> prioBox = new ModernComboBox<>(new String[]{"NORMAL", "URGENT"});
            JPanel p = new JPanel(new GridLayout(3, 2, 8, 8));
            p.add(new JLabel("Patient:")); p.add(pBox);
            p.add(new JLabel("Doctor:")); p.add(dBox);
            p.add(new JLabel("Priority:")); p.add(prioBox);

            if (new ModernDialog(this, "Issue Walk-In Queue Token", p, "Issue Token", "Cancel").showDialog()) {
                Patient pat = (Patient) pBox.getSelectedItem();
                Doctor doc = (Doctor) dBox.getSelectedItem();
                QueueToken qt = new QueueToken();
                qt.setTokenDate(LocalDate.now());
                qt.setPatientId(pat.getId());
                qt.setDoctorId(doc.getId());
                qt.setDepartmentId(doc.getDepartmentId());
                qt.setPriority((String) prioBox.getSelectedItem());
                qt.setStatus(QueueStatus.WAITING);
                qt.setEstimatedWaitMins(15);
                runAsync(() -> queueDao.issueToken(qt), saved -> {
                    JOptionPane.showMessageDialog(this, "Issued Token " + saved.getTokenNumber());
                    refreshData();
                });
            }
        });
    }

    private void openWaitingDisplay() {
        runAsync(() -> queueDao.findByDate(LocalDate.now()), list -> {
            JFrame display = new JFrame("HAMS 3.0 – Waiting Area Token Display");
            display.setSize(960, 620);
            display.setLocationRelativeTo(this);
            display.getContentPane().setBackground(DesignTokens.DARK_BG_MAIN);
            display.setLayout(new BorderLayout(12, 12));

            JLabel title = new JLabel("HOSPITAL WAITING AREA — LIVE TOKEN BOARD", SwingConstants.CENTER);
            title.setFont(new Font("SansSerif", Font.BOLD, 28));
            title.setForeground(DesignTokens.DARK_TEXT_MAIN);
            title.setBorder(BorderFactory.createEmptyBorder(18, 16, 8, 16));
            display.add(title, BorderLayout.NORTH);

            JTextArea board = new JTextArea();
            board.setEditable(false);
            board.setFont(new Font("Monospaced", Font.BOLD, 20));
            board.setBackground(DesignTokens.DARK_BG_SIDEBAR);
            board.setForeground(DesignTokens.DARK_PRIMARY);
            board.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));

            StringBuilder sb = new StringBuilder();
            for (QueueToken q : list) {
                if (q.getStatus() == QueueStatus.CALLED || q.getStatus() == QueueStatus.IN_CONSULTATION || q.getStatus() == QueueStatus.WAITING) {
                    sb.append(String.format("%-8s | %-22s | %-18s | %-15s%n",
                            q.getTokenNumber(), q.getPatientName(), q.getDoctorName(), q.getStatus()));
                }
            }
            board.setText(sb.length() > 0 ? sb.toString() : "No active tokens in queue.");
            display.add(new JScrollPane(board), BorderLayout.CENTER);
            display.setVisible(true);
        });
    }
}
