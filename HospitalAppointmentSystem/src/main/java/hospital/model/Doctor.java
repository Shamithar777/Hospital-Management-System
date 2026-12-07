package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Represents a Doctor in the hospital (inherits from Staff -> Person).
 */
public class Doctor extends Staff {
    private String specialization;
    private String qualification;
    private int experienceYears;
    private BigDecimal consultationFee = new BigDecimal("500.00");
    private int appointmentDurationMins = 30;
    private String availabilityStatus = "AVAILABLE";

    public Doctor() {}

    public Doctor(int id, String code, String fullName, String specialization, int departmentId,
                  String phone, String email, String qualification, int experienceYears,
                  BigDecimal consultationFee, int appointmentDurationMins,
                  String availabilityStatus, LocalDate joiningDate, boolean active) {
        super(id, code, fullName, "Unspecified", phone, email, active, null, departmentId, joiningDate);
        this.specialization = specialization;
        this.qualification = qualification;
        this.experienceYears = experienceYears;
        this.consultationFee = consultationFee;
        this.appointmentDurationMins = appointmentDurationMins;
        this.availabilityStatus = availabilityStatus;
    }

    @Override
    public String getRoleLabel() {
        return "Doctor";
    }

    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }

    public String getQualification() { return qualification; }
    public void setQualification(String qualification) { this.qualification = qualification; }

    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }

    public BigDecimal getConsultationFee() { return consultationFee; }
    public void setConsultationFee(BigDecimal consultationFee) { this.consultationFee = consultationFee; }

    public int getAppointmentDurationMins() { return appointmentDurationMins; }
    public void setAppointmentDurationMins(int appointmentDurationMins) { this.appointmentDurationMins = appointmentDurationMins; }

    public String getAvailabilityStatus() { return availabilityStatus; }
    public void setAvailabilityStatus(String availabilityStatus) { this.availabilityStatus = availabilityStatus; }
}
