package hospital.ui.panels;

import hospital.dao.AppointmentDao;
import hospital.dao.BillingDao;
import hospital.model.Appointment;
import hospital.model.Invoice;
import hospital.service.AnalyticsService;
import hospital.service.ReportExportService;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * HAMS 3.0 Reporting & Multi-Format Export module (PDF, Excel .xlsx, CSV).
 */
public class ReportsPanel extends BasePanel {
    private final AppointmentDao appointmentDao = new AppointmentDao();
    private final BillingDao billingDao = new BillingDao();
    private final AnalyticsService analytics = new AnalyticsService();

    private ModernComboBox<String> reportTypeCombo;
    private ModernComboBox<String> formatCombo;
    private ModernTable table;
    private JPanel tableHolder = new JPanel(new BorderLayout());
    private List<String> currentHeaders = new ArrayList<>();
    private List<List<String>> currentRows = new ArrayList<>();

    public ReportsPanel() {
        PageHeader header = new PageHeader(
                "Reports & Multi-Format Export",
                "Preview hospital datasets and export to PDF, Excel (.xlsx), or CSV");

        reportTypeCombo = new ModernComboBox<>(new String[]{
            "All Appointments", "Department Performance", "Doctor Performance",
            "Cancelled & No-Show", "Billing & Revenue"
        });
        formatCombo = new ModernComboBox<>(new String[]{"PDF", "Excel", "CSV"});
        reportTypeCombo.addActionListener(e -> refreshData());

        ModernButton exportBtn = new ModernButton("Export Report", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.REPORTS, 14, Color.WHITE));
        exportBtn.addActionListener(e -> exportReport());

        header.addAction(new JLabel("Report:"));
        header.addAction(reportTypeCombo);
        header.addAction(new JLabel("Format:"));
        header.addAction(formatCombo);
        header.addAction(exportBtn);
        add(header, BorderLayout.NORTH);

        tableHolder.setOpaque(false);
        add(tableHolder, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        String type = (String) reportTypeCombo.getSelectedItem();
        if (table != null) table.setLoading(true);
        runAsync(() -> buildReportData(type), data -> {
            currentHeaders = data.headers;
            currentRows = data.rows;

            tableHolder.removeAll();
            table = new ModernTable(data.headers.toArray(new String[0]), 30,
                    "No report rows", "Try selecting a different report type.");
            List<Object[]> rowObjs = new ArrayList<>();
            for (List<String> r : data.rows) rowObjs.add(r.toArray());
            table.setRows(rowObjs);
            tableHolder.add(table, BorderLayout.CENTER);
            tableHolder.revalidate();
            tableHolder.repaint();
        });
    }

    private ReportData buildReportData(String type) {
        ReportData d = new ReportData();
        if ("Department Performance".equals(type)) {
            d.headers = Arrays.asList("Department", "Total Appointments");
            for (Map.Entry<String, Integer> e : analytics.getAppointmentsByDepartment(null, null).entrySet()) {
                d.rows.add(Arrays.asList(e.getKey(), String.valueOf(e.getValue())));
            }
        } else if ("Doctor Performance".equals(type)) {
            d.headers = Arrays.asList("Doctor", "Total Appointments");
            for (Map.Entry<String, Integer> e : analytics.getAppointmentsByDoctor(null, null).entrySet()) {
                d.rows.add(Arrays.asList(e.getKey(), String.valueOf(e.getValue())));
            }
        } else if ("Cancelled & No-Show".equals(type)) {
            d.headers = Arrays.asList("Appt ID", "Patient", "Doctor", "Date", "Slot", "Status");
            for (Appointment a : appointmentDao.findAll()) {
                if ("CANCELLED".equals(a.getStatus().name()) || "NO_SHOW".equals(a.getStatus().name())) {
                    d.rows.add(Arrays.asList(a.getAppointmentId(), a.getPatientName(), a.getDoctor(),
                            a.getDate(), a.getTimeSlot(), a.getStatus().name()));
                }
            }
        } else if ("Billing & Revenue".equals(type)) {
            d.headers = Arrays.asList("Invoice", "Patient", "Total", "Paid", "Status");
            for (Invoice inv : billingDao.findAll(null, null)) {
                d.rows.add(Arrays.asList(inv.getInvoiceCode(), inv.getPatientName(),
                        inv.getTotalAmount().toString(), inv.getPaidAmount().toString(),
                        inv.getPaymentStatus().name()));
            }
        } else {
            d.headers = Arrays.asList("Appt ID", "Patient", "Department", "Doctor", "Date", "Slot", "Status");
            for (Appointment a : appointmentDao.findAll()) {
                d.rows.add(Arrays.asList(a.getAppointmentId(), a.getPatientName(), a.getDepartment(),
                        a.getDoctor(), a.getDate(), a.getTimeSlot(), a.getStatus().name()));
            }
        }
        return d;
    }

    private void exportReport() {
        String format = (String) formatCombo.getSelectedItem();
        String ext = "PDF".equals(format) ? ".pdf" : ("Excel".equals(format) ? ".xlsx" : ".csv");
        String title = (String) reportTypeCombo.getSelectedItem();
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(title.toLowerCase().replace(" ", "_") + ext));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File target = fc.getSelectedFile();

        runAsync(() -> {
            try {
                return ReportExportService.forFormat(format).exportTable(
                        "HAMS 3.0 - " + title, "Generated by Hospital Appointment Management System",
                        currentHeaders, currentRows, target);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, f -> JOptionPane.showMessageDialog(this, "Exported report to " + f.getAbsolutePath()));
    }

    private static class ReportData {
        List<String> headers = new ArrayList<>();
        List<List<String>> rows = new ArrayList<>();
    }
}
