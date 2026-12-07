package hospital.model;

import java.time.LocalDate;

/**
 * Base class for hospital staff members (Doctors, Receptionists, Admins).
 */
public abstract class Staff extends Person {
    private Integer userId;
    private int departmentId;
    private String departmentName;
    private LocalDate joiningDate;

    protected Staff() {}

    protected Staff(int id, String code, String fullName, String gender, String phone, String email,
                    boolean active, Integer userId, int departmentId, LocalDate joiningDate) {
        super(id, code, fullName, gender, phone, email, active);
        this.userId = userId;
        this.departmentId = departmentId;
        this.joiningDate = joiningDate;
    }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }

    public int getDepartmentId() { return departmentId; }
    public void setDepartmentId(int departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public LocalDate getJoiningDate() { return joiningDate; }
    public void setJoiningDate(LocalDate joiningDate) { this.joiningDate = joiningDate; }
}
