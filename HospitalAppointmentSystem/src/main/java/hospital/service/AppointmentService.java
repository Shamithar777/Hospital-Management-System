package hospital.service;

import hospital.dao.AppointmentDao;
import hospital.dao.AuditLogDao;
import hospital.dao.DoctorDao;
import hospital.db.DatabaseManager;
import hospital.model.Appointment;
import hospital.model.Doctor;
import hospital.model.enums.AppointmentStatus;
import hospital.security.SessionManager;
import hospital.service.contracts.AppointmentOperations;
import hospital.service.contracts.NotificationService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Appointment business logic service: validation, doctor schedule & leave checks,
 * smart slot suggestions, status transitions, notifications, and audit logging.
 */
public class AppointmentService implements AppointmentOperations {
    public static final String[] STANDARD_SLOTS = {
        "09:00 AM", "10:00 AM", "11:00 AM", "12:00 PM",
        "02:00 PM", "03:00 PM", "04:00 PM"
    };
    private static final DateTimeFormatter SLOT_TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
    private static final Pattern PATIENT_ID_PATTERN = Pattern.compile("^[A-Za-z]{1,3}\\d{2,6}$");

    private final AppointmentDao appointmentDao;
    private final DoctorDao doctorDao;
    private final AuditLogDao auditDao;
    private final NotificationService notificationService;

    public AppointmentService() {
        this(DatabaseManager.getInstance());
    }

    public AppointmentService(DatabaseManager db) {
        this.appointmentDao = new AppointmentDao(db);
        this.doctorDao = new DoctorDao(db);
        this.auditDao = new AuditLogDao(db);
        this.notificationService = new NotificationServiceImpl(db);
    }

    @Override
    public Appointment bookAppointment(Appointment a, Integer actorUserId) {
        validateSchedulingRules(a.getDoctorDbId(), a.getAppointmentDate(), a.getTimeSlot(), null);
        Appointment created = appointmentDao.createTransactional(a, actorUserId);
        auditDao.log(actorUserId, SessionManager.getCurrentUsername(), "BOOK_APPOINTMENT",
                "APPOINTMENT", created.getAppointmentId(),
                "Booked " + created.getPatientName() + " with " + created.getDoctor()
                + " on " + created.getDate() + " at " + created.getTimeSlot());
        notificationService.notifyAllAdmins("APPOINTMENT", "Appointment Booked",
                created.getAppointmentId() + ": " + created.getPatientName() + " with " + created.getDoctor());
        return created;
    }

    @Override
    public Appointment rescheduleAppointment(String appointmentCode, int newDoctorId, int newDepartmentId,
                                             LocalDate newDate, String newTimeSlot, String reason,
                                             Integer actorUserId) {
        validateSchedulingRules(newDoctorId, newDate, newTimeSlot, appointmentCode);
        Appointment updated = appointmentDao.rescheduleTransactional(
                appointmentCode, newDoctorId, newDepartmentId, newDate, newTimeSlot, reason, actorUserId);
        auditDao.log(actorUserId, SessionManager.getCurrentUsername(), "RESCHEDULE_APPOINTMENT",
                "APPOINTMENT", appointmentCode,
                "Rescheduled to " + newDate + " " + newTimeSlot);
        notificationService.notifyAllAdmins("APPOINTMENT", "Appointment Rescheduled",
                appointmentCode + " moved to " + newDate + " at " + newTimeSlot);
        return updated;
    }

    @Override
    public void cancelAppointment(String appointmentCode, String remarks, Integer actorUserId) {
        updateStatus(appointmentCode, AppointmentStatus.CANCELLED, remarks, actorUserId);
    }

    @Override
    public void updateStatus(String appointmentCode, AppointmentStatus newStatus, String remarks, Integer actorUserId) {
        Appointment existing = appointmentDao.findByCode(appointmentCode);
        if (existing == null) {
            throw new IllegalArgumentException("Appointment not found: " + appointmentCode);
        }
        if (existing.getStatus() != newStatus && !existing.getStatus().canTransitionTo(newStatus)) {
            throw new IllegalStateException("Cannot change status from " + existing.getStatus() + " to " + newStatus);
        }
        appointmentDao.updateStatusTransactional(appointmentCode, newStatus, remarks, actorUserId);
        auditDao.log(actorUserId, SessionManager.getCurrentUsername(), "STATUS_" + newStatus.name(),
                "APPOINTMENT", appointmentCode, remarks);
        if (newStatus == AppointmentStatus.CANCELLED) {
            notificationService.notifyAllAdmins("APPOINTMENT", "Appointment Cancelled",
                    appointmentCode + " was cancelled.");
        }
    }

    @Override
    public boolean isSlotAvailable(int doctorId, LocalDate date, String timeSlot, String ignoreAppointmentCode) {
        if (date == null || date.isBefore(LocalDate.now())) return false;
        if (doctorDao.isDoctorOnLeave(doctorId, date)) return false;
        LocalTime lt = parseSlotTime(timeSlot);
        if (lt != null && !doctorDao.isDoctorWorkingOn(doctorId, date, lt)) return false;
        return !appointmentDao.isSlotBooked(doctorId, date, timeSlot, ignoreAppointmentCode);
    }

    @Override
    public List<String> suggestAvailableSlots(int doctorId, LocalDate date) {
        List<String> available = new ArrayList<>();
        if (date == null || date.isBefore(LocalDate.now())) return available;
        for (String slot : STANDARD_SLOTS) {
            if (isSlotAvailable(doctorId, date, slot, null)) {
                available.add(slot);
            }
        }
        return available;
    }

    public List<Doctor> recommendAvailableDoctors(int departmentId, LocalDate date, String timeSlot) {
        List<Doctor> candidates = doctorDao.findByDepartment(departmentId, true);
        List<Doctor> available = new ArrayList<>();
        for (Doctor d : candidates) {
            if (isSlotAvailable(d.getId(), date, timeSlot, null)) {
                available.add(d);
            }
        }
        return available;
    }

    @Override
    public List<Appointment> searchAppointments(String query) {
        return appointmentDao.search(query);
    }

    public void validateSchedulingRules(int doctorId, LocalDate date, String timeSlot, String ignoreCode) {
        if (date == null) throw new IllegalArgumentException("Appointment date is required.");
        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Appointment date cannot be in the past.");
        }
        if (doctorDao.isDoctorOnLeave(doctorId, date)) {
            throw new IllegalStateException("Selected doctor is on approved leave on " + date + ".");
        }
        LocalTime lt = parseSlotTime(timeSlot);
        if (lt != null && !doctorDao.isDoctorWorkingOn(doctorId, date, lt)) {
            throw new IllegalStateException("Selected slot (" + timeSlot + ") is outside the doctor's working hours.");
        }
        if (appointmentDao.isSlotBooked(doctorId, date, timeSlot, ignoreCode)) {
            List<String> alternatives = suggestAvailableSlots(doctorId, date);
            String hint = alternatives.isEmpty()
                    ? "No remaining slots on " + date + "."
                    : "Available slots: " + String.join(", ", alternatives);
            throw new IllegalStateException("Doctor is already booked at " + timeSlot + " on " + date + ". " + hint);
        }
    }

    public static boolean isValidPatientCode(String code) {
        return code != null && PATIENT_ID_PATTERN.matcher(code.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && phone.trim().matches("\\d{10}");
    }

    private LocalTime parseSlotTime(String slot) {
        try {
            return LocalTime.parse(slot.trim().toUpperCase(Locale.ENGLISH), SLOT_TIME_FMT);
        } catch (Exception e) {
            return null;
        }
    }
}
