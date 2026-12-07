package hospital.model.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Represents the lifecycle states of an appointment with enforced transition rules.
 */
public enum AppointmentStatus {
    BOOKED,
    CONFIRMED,
    WAITING,
    CHECKED_IN,
    IN_CONSULTATION,
    COMPLETED,
    CANCELLED,
    NO_SHOW,
    RESCHEDULED;

    public boolean canTransitionTo(AppointmentStatus target) {
        if (target == null || this == target) return false;
        return allowedTransitions().contains(target);
    }

    public Set<AppointmentStatus> allowedTransitions() {
        switch (this) {
            case BOOKED:
                return EnumSet.of(CONFIRMED, WAITING, CHECKED_IN, RESCHEDULED, CANCELLED, NO_SHOW);
            case CONFIRMED:
                return EnumSet.of(WAITING, CHECKED_IN, RESCHEDULED, CANCELLED, NO_SHOW);
            case WAITING:
                return EnumSet.of(CHECKED_IN, IN_CONSULTATION, RESCHEDULED, CANCELLED, NO_SHOW);
            case CHECKED_IN:
                return EnumSet.of(IN_CONSULTATION, COMPLETED, CANCELLED, NO_SHOW);
            case IN_CONSULTATION:
                return EnumSet.of(COMPLETED);
            case RESCHEDULED:
                return EnumSet.of(BOOKED, CONFIRMED, CHECKED_IN, CANCELLED);
            case COMPLETED:
            case CANCELLED:
            case NO_SHOW:
            default:
                return EnumSet.noneOf(AppointmentStatus.class);
        }
    }

    public boolean releasesSlot() {
        return this == CANCELLED || this == RESCHEDULED || this == COMPLETED || this == NO_SHOW;
    }

    public static AppointmentStatus fromString(String s) {
        if (s == null) return BOOKED;
        for (AppointmentStatus st : values()) {
            if (st.name().equalsIgnoreCase(s.trim())) return st;
        }
        return BOOKED;
    }
}
