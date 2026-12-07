package hospital.model;

import java.math.BigDecimal;

public class Department {
    private int departmentId;
    private String name;
    private String description;
    private BigDecimal defaultFee = new BigDecimal("500.00");
    private boolean active = true;

    public Department() {}

    public Department(int departmentId, String name, String description, BigDecimal defaultFee, boolean active) {
        this.departmentId = departmentId;
        this.name = name;
        this.description = description;
        this.defaultFee = defaultFee;
        this.active = active;
    }

    public int getDepartmentId() { return departmentId; }
    public void setDepartmentId(int departmentId) { this.departmentId = departmentId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getDefaultFee() { return defaultFee; }
    public void setDefaultFee(BigDecimal defaultFee) { this.defaultFee = defaultFee; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return name;
    }
}
