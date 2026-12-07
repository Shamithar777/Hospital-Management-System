package hospital.ui.panels;

import hospital.dao.BillingDao;
import hospital.dao.PatientDao;
import hospital.model.Invoice;
import hospital.model.Patient;
import hospital.model.enums.PaymentMethod;
import hospital.model.enums.PaymentStatus;
import hospital.security.SessionManager;
import hospital.service.BillingService;
import hospital.service.ReportExportService;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * HAMS 3.0 Billing & Payment Management module.
 */
public class BillingPanel extends BasePanel {
    private final BillingDao billingDao = new BillingDao();
    private final PatientDao patientDao = new PatientDao();
    private final BillingService billingService = new BillingService();

    private ModernComboBox<String> statusFilter;
    private StatCard revenueCard;
    private StatCard outstandingCard;
    private ModernTable table;
    private List<Invoice> currentInvoices = new ArrayList<>();

    public BillingPanel() {
        PageHeader header = new PageHeader(
                "Billing & Payment Management",
                "Generate invoices, record simulated payments, issue refunds, and export PDF receipts");

        statusFilter = new ModernComboBox<>(new String[]{"ALL", "UNPAID", "PARTIALLY_PAID", "PAID", "REFUNDED"});
        statusFilter.addActionListener(e -> refreshData());

        ModernButton newInvBtn = new ModernButton("New Invoice", ModernButton.Variant.SUCCESS,
                AppIcons.of(AppIcons.Type.PLUS, 14, Color.WHITE));
        ModernButton payBtn = new ModernButton("Record Payment", ModernButton.Variant.SECONDARY);
        ModernButton refundBtn = new ModernButton("Refund", ModernButton.Variant.DANGER);
        ModernButton pdfBtn = new ModernButton("PDF Receipt", ModernButton.Variant.PRIMARY);

        newInvBtn.addActionListener(e -> createInvoiceDialog());
        payBtn.addActionListener(e -> recordPaymentDialog());
        refundBtn.addActionListener(e -> refundSelected());
        pdfBtn.addActionListener(e -> exportInvoicePdf());

        header.addAction(new JLabel("Status:"));
        header.addAction(statusFilter);
        header.addAction(newInvBtn);
        header.addAction(payBtn);
        header.addAction(refundBtn);
        header.addAction(pdfBtn);
        add(header, BorderLayout.NORTH);

        JPanel summaryRow = new JPanel(new GridLayout(1, 2, 12, 0));
        summaryRow.setOpaque(false);
        revenueCard = new StatCard("Collected Revenue (Filtered)", AppIcons.Type.REVENUE, DesignTokens.SUCCESS);
        outstandingCard = new StatCard("Outstanding Balance (Filtered)", AppIcons.Type.BILLING, DesignTokens.WARNING);
        summaryRow.add(revenueCard);
        summaryRow.add(outstandingCard);

        table = new ModernTable(new String[]{
                "Invoice Code", "Patient", "Consult Fee", "Addl Charges", "Discount", "Tax", "Total", "Paid", "Status"
        }, 25, "No invoices found", "Adjust status filter or create a new invoice.");

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(summaryRow, BorderLayout.NORTH);
        center.add(table, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        String sel = (String) statusFilter.getSelectedItem();
        PaymentStatus ps = "ALL".equals(sel) ? null : PaymentStatus.fromString(sel);
        runAsync(() -> billingDao.findAll(null, ps), list -> {
            currentInvoices = list;
            List<Object[]> rows = new ArrayList<>();
            BigDecimal collected = BigDecimal.ZERO;
            BigDecimal outstanding = BigDecimal.ZERO;
            for (Invoice inv : list) {
                rows.add(new Object[]{
                        inv.getInvoiceCode(), inv.getPatientName(), inv.getConsultationFee(),
                        inv.getAdditionalCharges(), inv.getDiscount(), inv.getTaxAmount(),
                        inv.getTotalAmount(), inv.getPaidAmount(), inv.getPaymentStatus()
                });
                collected = collected.add(inv.getPaidAmount());
                if (inv.getPaymentStatus() != PaymentStatus.REFUNDED) {
                    BigDecimal bal = inv.getTotalAmount().subtract(inv.getPaidAmount());
                    if (bal.compareTo(BigDecimal.ZERO) > 0) outstanding = outstanding.add(bal);
                }
            }
            table.setRows(rows);
            revenueCard.setMetric("INR " + collected, list.size() + " invoices");
            outstandingCard.setMetric("INR " + outstanding, "Pending");
        });
    }

    private void createInvoiceDialog() {
        runAsync(() -> patientDao.findAll(true), patients -> {
            if (patients.isEmpty()) return;
            ModernComboBox<Patient> pBox = new ModernComboBox<>(patients.toArray(new Patient[0]));
            ModernTextField feeF = new ModernTextField("600.00", 10);
            ModernTextField addF = new ModernTextField("0.00", 10);
            ModernTextField discF = new ModernTextField("0.00", 10);
            ModernTextField taxF = new ModernTextField("5.00", 10);

            JPanel p = new JPanel(new GridLayout(5, 2, 8, 8));
            p.add(new JLabel("Patient:")); p.add(pBox);
            p.add(new JLabel("Consultation Fee:")); p.add(feeF);
            p.add(new JLabel("Additional Charges:")); p.add(addF);
            p.add(new JLabel("Discount:")); p.add(discF);
            p.add(new JLabel("Tax Rate (%):")); p.add(taxF);

            if (new ModernDialog(this, "Create Invoice", p, "Create", "Cancel").showDialog()) {
                Patient pat = (Patient) pBox.getSelectedItem();
                runAsync(() -> billingService.createInvoice(pat.getId(), null,
                        new BigDecimal(feeF.getText().trim()),
                        new BigDecimal(addF.getText().trim()),
                        new BigDecimal(discF.getText().trim()),
                        new BigDecimal(taxF.getText().trim())), inv -> refreshData());
            }
        });
    }

    private void recordPaymentDialog() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= currentInvoices.size()) {
            JOptionPane.showMessageDialog(this, "Select an invoice first.");
            return;
        }
        Invoice inv = currentInvoices.get(row);
        BigDecimal balance = inv.getTotalAmount().subtract(inv.getPaidAmount());
        if (balance.compareTo(BigDecimal.ZERO) <= 0) {
            JOptionPane.showMessageDialog(this, "This invoice is already fully paid.");
            return;
        }

        ModernTextField amtF = new ModernTextField(balance.toString(), 12);
        ModernComboBox<PaymentMethod> methodBox = new ModernComboBox<>(PaymentMethod.values());
        ModernTextField refF = new ModernTextField("SIM-" + System.currentTimeMillis() % 100000, 14);

        JPanel p = new JPanel(new GridLayout(3, 2, 8, 8));
        p.add(new JLabel("Amount (INR):")); p.add(amtF);
        p.add(new JLabel("Method:")); p.add(methodBox);
        p.add(new JLabel("Reference #:")); p.add(refF);

        if (new ModernDialog(this, "Record Simulated Payment – " + inv.getInvoiceCode(), p, "Pay", "Cancel").showDialog()) {
            runAsync(() -> billingService.recordPayment(inv.getInvoiceId(),
                    new BigDecimal(amtF.getText().trim()),
                    (PaymentMethod) methodBox.getSelectedItem(),
                    refF.getText().trim(),
                    SessionManager.getCurrentUserId()), pay -> refreshData());
        }
    }

    private void refundSelected() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= currentInvoices.size()) return;
        Invoice inv = currentInvoices.get(row);
        if (JOptionPane.showConfirmDialog(this, "Mark " + inv.getInvoiceCode() + " as REFUNDED?",
                "Confirm Refund", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            runAsync(() -> billingService.refundInvoice(inv.getInvoiceId(), SessionManager.getCurrentUserId()),
                    res -> refreshData());
        }
    }

    private void exportInvoicePdf() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= currentInvoices.size()) {
            JOptionPane.showMessageDialog(this, "Select an invoice first.");
            return;
        }
        Invoice inv = currentInvoices.get(row);
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(inv.getInvoiceCode() + "_receipt.pdf"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();

        runAsync(() -> {
            List<String> headers = Arrays.asList("Invoice", "Patient", "Consult Fee", "Addl", "Discount", "Tax", "Total", "Paid", "Status");
            List<List<String>> rows = Arrays.asList(Arrays.asList(
                    inv.getInvoiceCode(), inv.getPatientName(),
                    inv.getConsultationFee().toString(), inv.getAdditionalCharges().toString(),
                    inv.getDiscount().toString(), inv.getTaxAmount().toString(),
                    inv.getTotalAmount().toString(), inv.getPaidAmount().toString(),
                    inv.getPaymentStatus().name()));
            try {
                return ReportExportService.forFormat("PDF").exportTable(
                        "HAMS 3.0 - Official Billing Receipt",
                        "Invoice " + inv.getInvoiceCode() + " | Patient: " + inv.getPatientName(),
                        headers, rows, file);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }, f -> JOptionPane.showMessageDialog(this, "Saved PDF receipt to " + f.getAbsolutePath()));
    }
}
