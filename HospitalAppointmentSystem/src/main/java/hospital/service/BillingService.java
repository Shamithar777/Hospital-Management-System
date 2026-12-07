package hospital.service;

import hospital.dao.AuditLogDao;
import hospital.dao.BillingDao;
import hospital.db.DatabaseManager;
import hospital.model.Invoice;
import hospital.model.Payment;
import hospital.model.enums.PaymentMethod;
import hospital.security.SessionManager;
import hospital.service.contracts.NotificationService;
import hospital.service.contracts.PaymentProcessor;

import java.math.BigDecimal;

public class BillingService implements PaymentProcessor {
    private final BillingDao billingDao;
    private final AuditLogDao auditDao;
    private final NotificationService notificationService;

    public BillingService() {
        this(DatabaseManager.getInstance());
    }

    public BillingService(DatabaseManager db) {
        this.billingDao = new BillingDao(db);
        this.auditDao = new AuditLogDao(db);
        this.notificationService = new NotificationServiceImpl(db);
    }

    @Override
    public Invoice createInvoice(int patientId, Integer appointmentId, BigDecimal consultationFee,
                                 BigDecimal additionalCharges, BigDecimal discount, BigDecimal taxRate) {
        Invoice inv = new Invoice();
        inv.setPatientId(patientId);
        inv.setAppointmentId(appointmentId);
        inv.setConsultationFee(consultationFee != null ? consultationFee : BigDecimal.ZERO);
        inv.setAdditionalCharges(additionalCharges != null ? additionalCharges : BigDecimal.ZERO);
        inv.setDiscount(discount != null ? discount : BigDecimal.ZERO);
        inv.setTaxRate(taxRate != null ? taxRate : new BigDecimal("5.00"));
        Invoice saved = billingDao.saveInvoice(inv);

        auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                "CREATE_INVOICE", "INVOICE", saved.getInvoiceCode(),
                "Invoice total: " + saved.getTotalAmount());
        notificationService.notifyAllAdmins("BILLING", "New Invoice Generated",
                saved.getInvoiceCode() + " for amount " + saved.getTotalAmount());
        return saved;
    }

    @Override
    public Payment recordPayment(int invoiceId, BigDecimal amount, PaymentMethod method,
                                 String referenceNo, Integer recordedBy) {
        Payment p = billingDao.recordPaymentTransactional(invoiceId, amount, method, referenceNo, recordedBy);
        auditDao.log(recordedBy, SessionManager.getCurrentUsername(),
                "RECORD_PAYMENT", "INVOICE", p.getInvoiceCode(),
                "Paid " + amount + " via " + method.getLabel());
        notificationService.notifyAllAdmins("BILLING", "Payment Received",
                "Payment of " + amount + " recorded for " + p.getInvoiceCode());
        return p;
    }

    @Override
    public Invoice refundInvoice(int invoiceId, Integer actorUserId) {
        Invoice inv = billingDao.refundInvoice(invoiceId);
        auditDao.log(actorUserId, SessionManager.getCurrentUsername(),
                "REFUND_INVOICE", "INVOICE", inv.getInvoiceCode(), "Invoice marked REFUNDED");
        return inv;
    }
}
