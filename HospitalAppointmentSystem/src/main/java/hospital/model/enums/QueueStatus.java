package hospital.model.enums;

public enum QueueStatus {
    WAITING,
    CALLED,
    IN_CONSULTATION,
    COMPLETED,
    SKIPPED;

    public static QueueStatus fromString(String s) {
        if (s == null) return WAITING;
        for (QueueStatus st : values()) {
            if (st.name().equalsIgnoreCase(s.trim())) return st;
        }
        return WAITING;
    }
}
