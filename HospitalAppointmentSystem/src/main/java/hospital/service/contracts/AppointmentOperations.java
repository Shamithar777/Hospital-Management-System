package hospital.service.contracts;

import hospital.model.Appointment;
import hospital.model.enums.AppointmentStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * Service contract for appointment booking, rescheduling, cancellation, and smart slot checks.
 */
public interface AppointmentOperations {
    Appointment bookAppointment(Appointment appointment, Integer actorUserId);
    Appointment rescheduleAppointment(String appointmentCode, int newDoctorId, int newDepartmentId,
                                      LocalDate newDate, String newTimeSlot, String reason, Integer actorUserId);
    void cancelAppointment(String appointmentCode, String remarks, Integer actorUserId);
    void updateStatus(String appointmentCode, AppointmentStatus newStatus, String remarks, Integer actorUserId);
    boolean isSlotAvailable(int doctorId, LocalDate date, String timeSlot, String ignoreAppointmentCode);
    List<String> suggestAvailableSlots(int doctorId, LocalDate date);
    List<Appointment> searchAppointments(String query);
}
