package hospital.service.contracts;

import hospital.model.Invoice;
import hospital.model.Payment;
import hospital.model.enums.PaymentMethod;
import java.math.BigDecimal;

/**
 * Service contract for invoice billing and simulated payment processing.
 */
public interface PaymentProcessor {
    Invoice createInvoice(int patientId, Integer appointmentId, BigDecimal consultationFee,
                          BigDecimal additionalCharges, BigDecimal discount, BigDecimal taxRate);
    Payment recordPayment(int invoiceId, BigDecimal amount, PaymentMethod method, String referenceNo, Integer recordedBy);
    Invoice refundInvoice(int invoiceId, Integer actorUserId);
}
