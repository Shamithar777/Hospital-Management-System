package hospital.model.enums;

public enum LeaveStatus {
    PENDING,
    APPROVED,
    REJECTED;

    public static LeaveStatus fromString(String s) {
        if (s == null) return PENDING;
        for (LeaveStatus st : values()) {
            if (st.name().equalsIgnoreCase(s.trim())) return st;
        }
        return PENDING;
    }
}
