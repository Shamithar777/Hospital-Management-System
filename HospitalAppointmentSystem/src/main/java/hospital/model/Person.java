package hospital.model;

/**
 * Abstract base class representing any person in the hospital system
 * (demonstrates OOP Abstraction, Encapsulation, and Inheritance).
 */
public abstract class Person {
    private int id;
    private String code;
    private String fullName;
    private String gender;
    private String phone;
    private String email;
    private boolean active = true;

    protected Person() {}

    protected Person(int id, String code, String fullName, String gender, String phone, String email, boolean active) {
        this.id = id;
        this.code = code;
        this.fullName = fullName;
        this.gender = gender;
        this.phone = phone;
        this.email = email;
        this.active = active;
    }

    /** Polymorphic role label implemented by subclasses. */
    public abstract String getRoleLabel();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return fullName + (code != null ? " (" + code + ")" : "");
    }
}
