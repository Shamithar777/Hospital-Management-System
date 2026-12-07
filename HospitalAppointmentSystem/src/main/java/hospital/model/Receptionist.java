package hospital.model;

import java.time.LocalDate;

/**
 * Represents a Receptionist staff member (inherits from Staff -> Person).
 */
public class Receptionist extends Staff {
    private String deskNumber;

    public Receptionist() {}

    public Receptionist(int id, String code, String fullName, String gender, String phone, String email,
                        boolean active, Integer userId, int departmentId, LocalDate joiningDate, String deskNumber) {
        super(id, code, fullName, gender, phone, email, active, userId, departmentId, joiningDate);
        this.deskNumber = deskNumber;
    }

    @Override
    public String getRoleLabel() {
        return "Receptionist";
    }

    public String getDeskNumber() { return deskNumber; }
    public void setDeskNumber(String deskNumber) { this.deskNumber = deskNumber; }
}
