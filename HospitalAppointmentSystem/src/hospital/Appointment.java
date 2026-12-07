package hospital;

import java.util.Objects;

public class Appointment {
    private final String appointmentId;
    private final String patientName;
    private final String patientId;
    private final int age;
    private final String gender;
    private final String phone;
    private final String department;
    private final String doctor;
    private final String date;      // dd-MM-yyyy
    private final String timeSlot;
    private final String reason;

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
    }

    public String getAppointmentId() { return appointmentId; }
    public String getPatientName() { return patientName; }
    public String getPatientId() { return patientId; }
    public int getAge() { return age; }
    public String getGender() { return gender; }
    public String getPhone() { return phone; }
    public String getDepartment() { return department; }
    public String getDoctor() { return doctor; }
    public String getDate() { return date; }
    public String getTimeSlot() { return timeSlot; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        return appointmentId + " - " + patientName + " (" + patientId + ") | "
                + department + " / " + doctor + " on " + date + " at " + timeSlot;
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
