package hospital.model.enums;

public enum PaymentStatus {
    UNPAID,
    PARTIALLY_PAID,
    PAID,
    REFUNDED;

    public static PaymentStatus fromString(String s) {
        if (s == null) return UNPAID;
        for (PaymentStatus st : values()) {
            if (st.name().equalsIgnoreCase(s.trim())) return st;
        }
        return UNPAID;
    }
}
