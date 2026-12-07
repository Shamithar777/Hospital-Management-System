package hospital.model;

import java.time.LocalDate;
import java.time.Period;

/**
 * Represents a Patient (inherits from Person). Automatically calculates age from date of birth when set.
 */
public class Patient extends Person {
    private Integer userId;
    private LocalDate dateOfBirth;
    private int age;
    private String address;
    private String emergencyContact;
    private String bloodGroup;
    private LocalDate registrationDate;

    public Patient() {}

    public Patient(int id, String patientCode, String fullName, LocalDate dateOfBirth, int age,
                   String gender, String phone, String email, String address,
                   String emergencyContact, String bloodGroup, LocalDate registrationDate, boolean active) {
        super(id, patientCode, fullName, gender, phone, email, active);
        this.dateOfBirth = dateOfBirth;
        this.age = (dateOfBirth != null) ? Period.between(dateOfBirth, LocalDate.now()).getYears() : age;
        this.address = address;
        this.emergencyContact = emergencyContact;
        this.bloodGroup = bloodGroup;
        this.registrationDate = registrationDate;
    }

    @Override
    public String getRoleLabel() {
        return "Patient";
    }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }

    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
        if (dateOfBirth != null) {
            this.age = Math.max(0, Period.between(dateOfBirth, LocalDate.now()).getYears());
        }
    }

    public int getAge() { return age; }
    public void setAge(int age) { this.age = age; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getEmergencyContact() { return emergencyContact; }
    public void setEmergencyContact(String emergencyContact) { this.emergencyContact = emergencyContact; }

    public String getBloodGroup() { return bloodGroup; }
    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }

    public LocalDate getRegistrationDate() { return registrationDate; }
    public void setRegistrationDate(LocalDate registrationDate) { this.registrationDate = registrationDate; }
}
