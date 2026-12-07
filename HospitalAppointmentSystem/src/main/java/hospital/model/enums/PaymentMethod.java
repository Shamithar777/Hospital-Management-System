package hospital.model.enums;

public enum PaymentMethod {
    CASH("Cash"),
    CARD("Card (Simulated)"),
    UPI("UPI (Simulated)"),
    BANK_TRANSFER("Bank Transfer (Simulated)");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PaymentMethod fromString(String s) {
        if (s == null) return CASH;
        for (PaymentMethod m : values()) {
            if (m.name().equalsIgnoreCase(s.trim())) return m;
        }
        return CASH;
    }
}
