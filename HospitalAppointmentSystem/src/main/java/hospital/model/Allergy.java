package hospital.model;

public class Allergy {
    private int allergyId;
    private int patientId;
    private String allergen;
    private String severity;
    private String reaction;

    public Allergy() {}

    public Allergy(int patientId, String allergen, String severity, String reaction) {
        this.patientId = patientId;
        this.allergen = allergen;
        this.severity = severity;
        this.reaction = reaction;
    }

    public int getAllergyId() { return allergyId; }
    public void setAllergyId(int allergyId) { this.allergyId = allergyId; }

    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }

    public String getAllergen() { return allergen; }
    public void setAllergen(String allergen) { this.allergen = allergen; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getReaction() { return reaction; }
    public void setReaction(String reaction) { this.reaction = reaction; }
}
