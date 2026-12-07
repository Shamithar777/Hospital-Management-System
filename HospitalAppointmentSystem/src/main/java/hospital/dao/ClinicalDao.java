package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ClinicalDao {
    private static final Logger logger = LoggerFactory.getLogger(ClinicalDao.class);
    private final DatabaseManager db;

    public ClinicalDao() {
        this(DatabaseManager.getInstance());
    }

    public ClinicalDao(DatabaseManager db) {
        this.db = db;
    }

    public MedicalRecord getOrCreateMedicalRecord(int patientId, String bloodGroup) {
        String findSql = "SELECT m.*, p.full_name, p.patient_code FROM medical_records m "
                + "JOIN patients p ON m.patient_id = p.patient_id WHERE m.patient_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(findSql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    MedicalRecord mr = new MedicalRecord();
                    mr.setRecordId(rs.getInt("record_id"));
                    mr.setPatientId(patientId);
                    mr.setPatientName(rs.getString("full_name"));
                    mr.setPatientCode(rs.getString("patient_code"));
                    mr.setBloodGroup(rs.getString("blood_group"));
                    mr.setChronicConditions(rs.getString("chronic_conditions"));
                    mr.setFamilyHistory(rs.getString("family_history"));
                    mr.setNotes(rs.getString("notes"));
                    mr.setAllergies(getAllergies(patientId));
                    return mr;
                }
            }
        } catch (SQLException e) {
            logger.error("Error fetching medical record: {}", e.getMessage());
        }

        String insertSql = "INSERT INTO medical_records (patient_id, blood_group, chronic_conditions, family_history, notes) "
                + "VALUES (?, ?, 'None recorded', 'None recorded', '')";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setInt(1, patientId);
            ps.setString(2, bloodGroup);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("Error creating medical record: {}", e.getMessage());
        }
        MedicalRecord mr = new MedicalRecord();
        mr.setPatientId(patientId);
        mr.setBloodGroup(bloodGroup);
        mr.setChronicConditions("None recorded");
        mr.setFamilyHistory("None recorded");
        mr.setAllergies(getAllergies(patientId));
        return mr;
    }

    public void updateMedicalRecord(MedicalRecord mr) {
        String sql = "UPDATE medical_records SET blood_group = ?, chronic_conditions = ?, family_history = ?, "
                + "notes = ?, updated_at = CURRENT_TIMESTAMP WHERE patient_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, mr.getBloodGroup());
            ps.setString(2, mr.getChronicConditions());
            ps.setString(3, mr.getFamilyHistory());
            ps.setString(4, mr.getNotes());
            ps.setInt(5, mr.getPatientId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update medical record", e);
        }
    }

    public List<Allergy> getAllergies(int patientId) {
        List<Allergy> list = new ArrayList<>();
        String sql = "SELECT * FROM allergies WHERE patient_id = ? ORDER BY allergy_id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Allergy a = new Allergy();
                    a.setAllergyId(rs.getInt("allergy_id"));
                    a.setPatientId(patientId);
                    a.setAllergen(rs.getString("allergen"));
                    a.setSeverity(rs.getString("severity"));
                    a.setReaction(rs.getString("reaction"));
                    list.add(a);
                }
            }
        } catch (SQLException e) {
            logger.error("Error listing allergies: {}", e.getMessage());
        }
        return list;
    }

    public void addAllergy(Allergy a) {
        String sql = "INSERT INTO allergies (patient_id, allergen, severity, reaction) VALUES (?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, a.getPatientId());
            ps.setString(2, a.getAllergen());
            ps.setString(3, a.getSeverity());
            ps.setString(4, a.getReaction());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to add allergy", e);
        }
    }

    public String nextConsultationCode() {
        int max = 0;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT consultation_code FROM consultations");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String c = rs.getString(1);
                if (c != null && c.startsWith("CON")) {
                    try { max = Math.max(max, Integer.parseInt(c.substring(3))); } catch (NumberFormatException ignored) {}
                }
            }
        } catch (SQLException ignored) {}
        return String.format("CON%04d", max + 1);
    }

    public Consultation saveConsultation(Consultation c) {
        String sql = "INSERT INTO consultations (consultation_code, appointment_id, patient_id, doctor_id, "
                + "consultation_date, symptoms, diagnosis, doctor_notes, treatment_plan, follow_up_date) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (c.getConsultationCode() == null || c.getConsultationCode().isEmpty()) {
                c.setConsultationCode(nextConsultationCode());
            }
            ps.setString(1, c.getConsultationCode());
            if (c.getAppointmentId() != null) ps.setInt(2, c.getAppointmentId()); else ps.setNull(2, Types.INTEGER);
            ps.setInt(3, c.getPatientId());
            ps.setInt(4, c.getDoctorId());
            ps.setDate(5, Date.valueOf(c.getConsultationDate() != null ? c.getConsultationDate() : LocalDate.now()));
            ps.setString(6, c.getSymptoms());
            ps.setString(7, c.getDiagnosis());
            ps.setString(8, c.getDoctorNotes());
            ps.setString(9, c.getTreatmentPlan());
            if (c.getFollowUpDate() != null) ps.setDate(10, Date.valueOf(c.getFollowUpDate())); else ps.setNull(10, Types.DATE);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) c.setConsultationId(keys.getInt(1));
            }
            return c;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save consultation: " + e.getMessage(), e);
        }
    }

    public List<Consultation> findConsultations(Integer patientId, Integer doctorId) {
        List<Consultation> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT c.*, p.full_name AS patient_name, p.patient_code, d.full_name AS doctor_name "
                + "FROM consultations c "
                + "JOIN patients p ON c.patient_id = p.patient_id "
                + "JOIN doctors d ON c.doctor_id = d.doctor_id WHERE 1=1 ");
        if (patientId != null) sql.append("AND c.patient_id = ? ");
        if (doctorId != null) sql.append("AND c.doctor_id = ? ");
        sql.append("ORDER BY c.consultation_date DESC, c.consultation_id DESC");
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (patientId != null) ps.setInt(idx++, patientId);
            if (doctorId != null) ps.setInt(idx, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Consultation c = new Consultation();
                    c.setConsultationId(rs.getInt("consultation_id"));
                    c.setConsultationCode(rs.getString("consultation_code"));
                    int aid = rs.getInt("appointment_id");
                    c.setAppointmentId(rs.wasNull() ? null : aid);
                    c.setPatientId(rs.getInt("patient_id"));
                    c.setPatientName(rs.getString("patient_name"));
                    c.setPatientCode(rs.getString("patient_code"));
                    c.setDoctorId(rs.getInt("doctor_id"));
                    c.setDoctorName(rs.getString("doctor_name"));
                    c.setConsultationDate(rs.getDate("consultation_date").toLocalDate());
                    c.setSymptoms(rs.getString("symptoms"));
                    c.setDiagnosis(rs.getString("diagnosis"));
                    c.setDoctorNotes(rs.getString("doctor_notes"));
                    c.setTreatmentPlan(rs.getString("treatment_plan"));
                    Date fu = rs.getDate("follow_up_date");
                    if (fu != null) c.setFollowUpDate(fu.toLocalDate());
                    list.add(c);
                }
            }
        } catch (SQLException e) {
            logger.error("Error listing consultations: {}", e.getMessage());
        }
        return list;
    }

    public String nextPrescriptionCode() {
        int max = 0;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT prescription_code FROM prescriptions");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String c = rs.getString(1);
                if (c != null && c.startsWith("RX")) {
                    try { max = Math.max(max, Integer.parseInt(c.substring(2))); } catch (NumberFormatException ignored) {}
                }
            }
        } catch (SQLException ignored) {}
        return String.format("RX%04d", max + 1);
    }

    public Prescription savePrescription(Prescription rx) {
        String rxSql = "INSERT INTO prescriptions (prescription_code, patient_id, doctor_id, consultation_id, "
                + "prescription_date, status, notes, is_demo) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        String itemSql = "INSERT INTO prescription_items (prescription_id, medication_name, dosage, frequency, duration, instructions) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (rx.getPrescriptionCode() == null || rx.getPrescriptionCode().isEmpty()) {
                    rx.setPrescriptionCode(nextPrescriptionCode());
                }
                try (PreparedStatement ps = conn.prepareStatement(rxSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, rx.getPrescriptionCode());
                    ps.setInt(2, rx.getPatientId());
                    ps.setInt(3, rx.getDoctorId());
                    if (rx.getConsultationId() != null) ps.setInt(4, rx.getConsultationId()); else ps.setNull(4, Types.INTEGER);
                    ps.setDate(5, Date.valueOf(rx.getPrescriptionDate() != null ? rx.getPrescriptionDate() : LocalDate.now()));
                    ps.setString(6, rx.getStatus());
                    ps.setString(7, rx.getNotes());
                    ps.setBoolean(8, rx.isDemo());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) rx.setPrescriptionId(keys.getInt(1));
                    }
                }
                try (PreparedStatement ips = conn.prepareStatement(itemSql)) {
                    for (PrescriptionItem item : rx.getItems()) {
                        ips.setInt(1, rx.getPrescriptionId());
                        ips.setString(2, item.getMedicationName());
                        ips.setString(3, item.getDosage());
                        ips.setString(4, item.getFrequency());
                        ips.setString(5, item.getDuration());
                        ips.setString(6, item.getInstructions());
                        ips.addBatch();
                    }
                    ips.executeBatch();
                }
                conn.commit();
                return rx;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save prescription: " + e.getMessage(), e);
        }
    }

    public List<Prescription> findPrescriptions(Integer patientId, Integer doctorId) {
        List<Prescription> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT pr.*, p.full_name AS patient_name, p.patient_code, d.full_name AS doctor_name "
                + "FROM prescriptions pr "
                + "JOIN patients p ON pr.patient_id = p.patient_id "
                + "JOIN doctors d ON pr.doctor_id = d.doctor_id WHERE 1=1 ");
        if (patientId != null) sql.append("AND pr.patient_id = ? ");
        if (doctorId != null) sql.append("AND pr.doctor_id = ? ");
        sql.append("ORDER BY pr.prescription_date DESC, pr.prescription_id DESC");

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (patientId != null) ps.setInt(idx++, patientId);
            if (doctorId != null) ps.setInt(idx, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Prescription rx = new Prescription();
                    rx.setPrescriptionId(rs.getInt("prescription_id"));
                    rx.setPrescriptionCode(rs.getString("prescription_code"));
                    rx.setPatientId(rs.getInt("patient_id"));
                    rx.setPatientName(rs.getString("patient_name"));
                    rx.setPatientCode(rs.getString("patient_code"));
                    rx.setDoctorId(rs.getInt("doctor_id"));
                    rx.setDoctorName(rs.getString("doctor_name"));
                    int cid = rs.getInt("consultation_id");
                    rx.setConsultationId(rs.wasNull() ? null : cid);
                    rx.setPrescriptionDate(rs.getDate("prescription_date").toLocalDate());
                    rx.setStatus(rs.getString("status"));
                    rx.setNotes(rs.getString("notes"));
                    rx.setDemo(rs.getBoolean("is_demo"));
                    rx.setItems(findPrescriptionItems(conn, rx.getPrescriptionId()));
                    list.add(rx);
                }
            }
        } catch (SQLException e) {
            logger.error("Error listing prescriptions: {}", e.getMessage());
        }
        return list;
    }

    private List<PrescriptionItem> findPrescriptionItems(Connection conn, int prescriptionId) throws SQLException {
        List<PrescriptionItem> items = new ArrayList<>();
        String sql = "SELECT * FROM prescription_items WHERE prescription_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, prescriptionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PrescriptionItem item = new PrescriptionItem();
                    item.setItemId(rs.getInt("item_id"));
                    item.setPrescriptionId(prescriptionId);
                    item.setMedicationName(rs.getString("medication_name"));
                    item.setDosage(rs.getString("dosage"));
                    item.setFrequency(rs.getString("frequency"));
                    item.setDuration(rs.getString("duration"));
                    item.setInstructions(rs.getString("instructions"));
                    items.add(item);
                }
            }
        }
        return items;
    }
}
