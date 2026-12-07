package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.Invoice;
import hospital.model.InvoiceItem;
import hospital.model.Payment;
import hospital.model.enums.PaymentMethod;
import hospital.model.enums.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class BillingDao {
    private static final Logger logger = LoggerFactory.getLogger(BillingDao.class);
    private final DatabaseManager db;

    public BillingDao() {
        this(DatabaseManager.getInstance());
    }

    public BillingDao(DatabaseManager db) {
        this.db = db;
    }

    public String nextInvoiceCode() {
        int max = 0;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT invoice_code FROM invoices");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String c = rs.getString(1);
                if (c != null && c.startsWith("INV")) {
                    try { max = Math.max(max, Integer.parseInt(c.substring(3))); } catch (NumberFormatException ignored) {}
                }
            }
        } catch (SQLException ignored) {}
        return String.format("INV%04d", max + 1);
    }

    public Invoice saveInvoice(Invoice inv) {
        inv.recalculateTotals();
        String sql = "INSERT INTO invoices (invoice_code, patient_id, appointment_id, consultation_fee, "
                + "additional_charges, discount, tax_rate, tax_amount, total_amount, paid_amount, payment_status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String itemSql = "INSERT INTO invoice_items (invoice_id, description, quantity, unit_price, line_total) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (inv.getInvoiceCode() == null || inv.getInvoiceCode().isEmpty()) {
                    inv.setInvoiceCode(nextInvoiceCode());
                }
                try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, inv.getInvoiceCode());
                    ps.setInt(2, inv.getPatientId());
                    if (inv.getAppointmentId() != null) ps.setInt(3, inv.getAppointmentId()); else ps.setNull(3, Types.INTEGER);
                    ps.setBigDecimal(4, inv.getConsultationFee());
                    ps.setBigDecimal(5, inv.getAdditionalCharges());
                    ps.setBigDecimal(6, inv.getDiscount());
                    ps.setBigDecimal(7, inv.getTaxRate());
                    ps.setBigDecimal(8, inv.getTaxAmount());
                    ps.setBigDecimal(9, inv.getTotalAmount());
                    ps.setBigDecimal(10, inv.getPaidAmount());
                    ps.setString(11, inv.getPaymentStatus().name());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) inv.setInvoiceId(keys.getInt(1));
                    }
                }
                if (!inv.getItems().isEmpty()) {
                    try (PreparedStatement ips = conn.prepareStatement(itemSql)) {
                        for (InvoiceItem item : inv.getItems()) {
                            ips.setInt(1, inv.getInvoiceId());
                            ips.setString(2, item.getDescription());
                            ips.setInt(3, item.getQuantity());
                            ips.setBigDecimal(4, item.getUnitPrice());
                            ips.setBigDecimal(5, item.getLineTotal());
                            ips.addBatch();
                        }
                        ips.executeBatch();
                    }
                }
                conn.commit();
                return findById(inv.getInvoiceId());
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create invoice: " + e.getMessage(), e);
        }
    }

    public Payment recordPaymentTransactional(int invoiceId, BigDecimal amount, PaymentMethod method,
                                              String referenceNo, Integer recordedBy) {
        Invoice inv = findById(invoiceId);
        if (inv == null) throw new IllegalArgumentException("Invoice not found: " + invoiceId);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }

        String paySql = "INSERT INTO payments (invoice_id, amount, payment_method, reference_no, status, recorded_by) "
                + "VALUES (?, ?, ?, ?, 'COMPLETED', ?)";
        String updSql = "UPDATE invoices SET paid_amount = ?, payment_status = ? WHERE invoice_id = ?";

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Payment p = new Payment();
                p.setInvoiceId(invoiceId);
                p.setInvoiceCode(inv.getInvoiceCode());
                p.setAmount(amount);
                p.setPaymentMethod(method);
                p.setReferenceNo(referenceNo);
                p.setRecordedBy(recordedBy);

                try (PreparedStatement ps = conn.prepareStatement(paySql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, invoiceId);
                    ps.setBigDecimal(2, amount);
                    ps.setString(3, method.name());
                    ps.setString(4, referenceNo);
                    if (recordedBy != null) ps.setInt(5, recordedBy); else ps.setNull(5, Types.INTEGER);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) p.setPaymentId(keys.getInt(1));
                    }
                }

                inv.setPaidAmount(inv.getPaidAmount().add(amount));
                inv.recalculateTotals();
                try (PreparedStatement ups = conn.prepareStatement(updSql)) {
                    ups.setBigDecimal(1, inv.getPaidAmount());
                    ups.setString(2, inv.getPaymentStatus().name());
                    ups.setInt(3, invoiceId);
                    ups.executeUpdate();
                }

                conn.commit();
                return p;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to record payment: " + e.getMessage(), e);
        }
    }

    public Invoice refundInvoice(int invoiceId) {
        String sql = "UPDATE invoices SET payment_status = 'REFUNDED' WHERE invoice_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, invoiceId);
            ps.executeUpdate();
            return findById(invoiceId);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to refund invoice", e);
        }
    }

    public Invoice findById(int invoiceId) {
        String sql = "SELECT i.*, p.full_name AS patient_name, p.patient_code FROM invoices i "
                + "JOIN patients p ON i.patient_id = p.patient_id WHERE i.invoice_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, invoiceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapInvoice(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding invoice: {}", e.getMessage());
        }
        return null;
    }

    public List<Invoice> findAll(Integer patientId, PaymentStatus statusFilter) {
        List<Invoice> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT i.*, p.full_name AS patient_name, p.patient_code FROM invoices i "
                + "JOIN patients p ON i.patient_id = p.patient_id WHERE 1=1 ");
        if (patientId != null) sql.append("AND i.patient_id = ? ");
        if (statusFilter != null) sql.append("AND i.payment_status = ? ");
        sql.append("ORDER BY i.invoice_id DESC");

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (patientId != null) ps.setInt(idx++, patientId);
            if (statusFilter != null) ps.setString(idx, statusFilter.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapInvoice(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing invoices: {}", e.getMessage());
        }
        return list;
    }

    public List<Payment> findRecentPayments(int limit) {
        List<Payment> list = new ArrayList<>();
        String sql = "SELECT pay.*, i.invoice_code FROM payments pay "
                + "JOIN invoices i ON pay.invoice_id = i.invoice_id ORDER BY pay.payment_id DESC LIMIT ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Payment p = new Payment();
                    p.setPaymentId(rs.getInt("payment_id"));
                    p.setInvoiceId(rs.getInt("invoice_id"));
                    p.setInvoiceCode(rs.getString("invoice_code"));
                    p.setAmount(rs.getBigDecimal("amount"));
                    p.setPaymentMethod(PaymentMethod.fromString(rs.getString("payment_method")));
                    p.setReferenceNo(rs.getString("reference_no"));
                    p.setStatus(rs.getString("status"));
                    Timestamp ts = rs.getTimestamp("paid_at");
                    if (ts != null) p.setPaidAt(ts.toLocalDateTime());
                    list.add(p);
                }
            }
        } catch (SQLException e) {
            logger.error("Error listing payments: {}", e.getMessage());
        }
        return list;
    }

    private Invoice mapInvoice(ResultSet rs) throws SQLException {
        Invoice inv = new Invoice();
        inv.setInvoiceId(rs.getInt("invoice_id"));
        inv.setInvoiceCode(rs.getString("invoice_code"));
        inv.setPatientId(rs.getInt("patient_id"));
        inv.setPatientName(rs.getString("patient_name"));
        inv.setPatientCode(rs.getString("patient_code"));
        int aid = rs.getInt("appointment_id");
        inv.setAppointmentId(rs.wasNull() ? null : aid);
        inv.setConsultationFee(rs.getBigDecimal("consultation_fee"));
        inv.setAdditionalCharges(rs.getBigDecimal("additional_charges"));
        inv.setDiscount(rs.getBigDecimal("discount"));
        inv.setTaxRate(rs.getBigDecimal("tax_rate"));
        inv.setTaxAmount(rs.getBigDecimal("tax_amount"));
        inv.setTotalAmount(rs.getBigDecimal("total_amount"));
        inv.setPaidAmount(rs.getBigDecimal("paid_amount"));
        inv.setPaymentStatus(PaymentStatus.fromString(rs.getString("payment_status")));
        Timestamp ts = rs.getTimestamp("issued_at");
        if (ts != null) inv.setIssuedAt(ts.toLocalDateTime());
        return inv;
    }
}
