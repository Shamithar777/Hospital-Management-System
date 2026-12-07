package hospital.model;

import hospital.model.enums.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Represents a patient appointment (demonstrates Composition with Patient and Doctor references
 * as well as backward-compatible fields from HAMS 1.0).
 */
public class Appointment {
    private static final DateTimeFormatter LEGACY_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private int dbId;
    private String appointmentId; // e.g., APT001
    private int patientDbId;
    private String patientName;
    private String patientId;     // e.g., P101
    private int age;
    private String gender;
    private String phone;
    private int departmentDbId;
    private String department;
    private int doctorDbId;
    private String doctor;
    private LocalDate appointmentDate;
    private String date;          // dd-MM-yyyy
    private String timeSlot;
    private int durationMins = 30;
    private String reason;
    private AppointmentStatus status = AppointmentStatus.BOOKED;
    private String priority = "NORMAL";
    private String notes = "";
    private Integer createdBy;
    private LocalDateTime bookingDate;
    private LocalDateTime lastModified;

    public Appointment() {}

    /** Backward-compatible constructor from HAMS 1.0. */
    public Appointment(String appointmentId, String patientName, String patientId,
                       int age, String gender, String phone, String department,
                       String doctor, String date, String timeSlot, String reason) {
        this.appointmentId = appointmentId;
        this.patientName = patientName;
        this.patientId = patientId;
        this.age = age;
        this.gender = gender;
        this.phone = phone;
        this.department = department;
        this.doctor = doctor;
        this.date = date;
        this.timeSlot = timeSlot;
        this.reason = reason;
        if (date != null && !date.isEmpty()) {
            try {
                this.appointmentDate = LocalDate.parse(date, LEGACY_DATE);
            } catch (Exception ignored) {}
        }
    }

    public int getDbId() { return dbId; }
    public void setDbId(int dbId) { this.dbId = dbId; }

    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }

    public int getPatientDbId() { return patientDbId; }
    public void setPatientDbId(int patientDbId) { this.patientDbId = patientDbId; }

    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }

    public String getPatientId() { return patientId; }
    public void setPatientId(String patientId) { this.patientId = patientId; }

    public int getAge() { return age; }
    public void setAge(int age) { this.age = age; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public int getDepartmentDbId() { return departmentDbId; }
    public void setDepartmentDbId(int departmentDbId) { this.departmentDbId = departmentDbId; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public int getDoctorDbId() { return doctorDbId; }
    public void setDoctorDbId(int doctorDbId) { this.doctorDbId = doctorDbId; }

    public String getDoctor() { return doctor; }
    public void setDoctor(String doctor) { this.doctor = doctor; }

    public LocalDate getAppointmentDate() { return appointmentDate; }
    public void setAppointmentDate(LocalDate appointmentDate) {
        this.appointmentDate = appointmentDate;
        if (appointmentDate != null) {
            this.date = appointmentDate.format(LEGACY_DATE);
        }
    }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

    public int getDurationMins() { return durationMins; }
    public void setDurationMins(int durationMins) { this.durationMins = durationMins; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public AppointmentStatus getStatus() { return status; }
    public void setStatus(AppointmentStatus status) { this.status = status; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Integer getCreatedBy() { return createdBy; }
    public void setCreatedBy(Integer createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getBookingDate() { return bookingDate; }
    public void setBookingDate(LocalDateTime bookingDate) { this.bookingDate = bookingDate; }

    public LocalDateTime getLastModified() { return lastModified; }
    public void setLastModified(LocalDateTime lastModified) { this.lastModified = lastModified; }

    @Override
    public String toString() {
        return appointmentId + " - " + patientName + " (" + patientId + ") | "
                + department + " / " + doctor + " on " + date + " at " + timeSlot + " [" + status + "]";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Appointment)) return false;
        Appointment that = (Appointment) o;
        return Objects.equals(appointmentId, that.appointmentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(appointmentId);
    }
}
