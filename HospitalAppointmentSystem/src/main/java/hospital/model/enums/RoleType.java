package hospital.model.enums;

public enum RoleType {
    SUPER_ADMIN("Super Admin"),
    ADMIN("Administrator"),
    RECEPTIONIST("Receptionist"),
    DOCTOR("Doctor"),
    PATIENT("Patient");

    private final String displayName;

    RoleType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static RoleType fromString(String value) {
        if (value == null) return PATIENT;
        for (RoleType r : values()) {
            if (r.name().equalsIgnoreCase(value.trim())) return r;
        }
        return PATIENT;
    }
}
