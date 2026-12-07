package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.Patient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PatientDao {
    private static final Logger logger = LoggerFactory.getLogger(PatientDao.class);
    private final DatabaseManager db;

    public PatientDao() {
        this(DatabaseManager.getInstance());
    }

    public PatientDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Patient> findAll(boolean activeOnly) {
        List<Patient> list = new ArrayList<>();
        String sql = "SELECT * FROM patients " + (activeOnly ? "WHERE active = TRUE " : "") + "ORDER BY patient_id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            logger.error("Error listing patients: {}", e.getMessage());
        }
        return list;
    }

    public Patient findById(int id) {
        String sql = "SELECT * FROM patients WHERE patient_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding patient {}: {}", id, e.getMessage());
        }
        return null;
    }

    public Patient findByCode(String code) {
        if (code == null) return null;
        String sql = "SELECT * FROM patients WHERE UPPER(patient_code) = UPPER(?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding patient code {}: {}", code, e.getMessage());
        }
        return null;
    }

    public Patient findByUserId(int userId) {
        String sql = "SELECT * FROM patients WHERE user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding patient by userId {}: {}", userId, e.getMessage());
        }
        return null;
    }

    public Patient findByNameAndPhone(String fullName, String phone) {
        String sql = "SELECT * FROM patients WHERE LOWER(full_name) = LOWER(?) AND phone = ? LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fullName.trim());
            ps.setString(2, phone.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error checking duplicate patient: {}", e.getMessage());
        }
        return null;
    }

    public List<Patient> search(String query) {
        if (query == null || query.trim().isEmpty()) return findAll(false);
        List<Patient> list = new ArrayList<>();
        String q = "%" + query.trim().toLowerCase() + "%";
        String sql = "SELECT * FROM patients WHERE LOWER(patient_code) LIKE ? OR LOWER(full_name) LIKE ? "
                + "OR LOWER(phone) LIKE ? OR LOWER(COALESCE(email,'')) LIKE ? ORDER BY patient_id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, q);
            ps.setString(2, q);
            ps.setString(3, q);
            ps.setString(4, q);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error searching patients: {}", e.getMessage());
        }
        return list;
    }

    public String nextPatientCode() {
        int max = 100;
        String sql = "SELECT patient_code FROM patients";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String c = rs.getString(1);
                if (c != null && c.toUpperCase().startsWith("P")) {
                    try {
                        int n = Integer.parseInt(c.substring(1));
                        if (n > max) max = n;
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (SQLException e) {
            logger.error("Error generating patient code: {}", e.getMessage());
        }
        return "P" + (max + 1);
    }

    public Patient save(Patient p) {
        String sql = "INSERT INTO patients (patient_code, user_id, full_name, date_of_birth, age, gender, "
                + "phone, email, address, emergency_contact, blood_group, registration_date, active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (p.getCode() == null || p.getCode().isEmpty()) {
                p.setCode(nextPatientCode());
            }
            ps.setString(1, p.getCode().toUpperCase());
            if (p.getUserId() != null) ps.setInt(2, p.getUserId()); else ps.setNull(2, Types.INTEGER);
            ps.setString(3, p.getFullName());
            if (p.getDateOfBirth() != null) ps.setDate(4, Date.valueOf(p.getDateOfBirth()));
            else ps.setNull(4, Types.DATE);
            ps.setInt(5, p.getAge());
            ps.setString(6, p.getGender());
            ps.setString(7, p.getPhone());
            ps.setString(8, p.getEmail());
            ps.setString(9, p.getAddress());
            ps.setString(10, p.getEmergencyContact());
            ps.setString(11, p.getBloodGroup());
            ps.setDate(12, Date.valueOf(p.getRegistrationDate() != null ? p.getRegistrationDate() : LocalDate.now()));
            ps.setBoolean(13, p.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) p.setId(keys.getInt(1));
            }
            return p;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save patient: " + e.getMessage(), e);
        }
    }

    public void update(Patient p) {
        String sql = "UPDATE patients SET full_name = ?, date_of_birth = ?, age = ?, gender = ?, phone = ?, "
                + "email = ?, address = ?, emergency_contact = ?, blood_group = ?, active = ? WHERE patient_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getFullName());
            if (p.getDateOfBirth() != null) ps.setDate(2, Date.valueOf(p.getDateOfBirth()));
            else ps.setNull(2, Types.DATE);
            ps.setInt(3, p.getAge());
            ps.setString(4, p.getGender());
            ps.setString(5, p.getPhone());
            ps.setString(6, p.getEmail());
            ps.setString(7, p.getAddress());
            ps.setString(8, p.getEmergencyContact());
            ps.setString(9, p.getBloodGroup());
            ps.setBoolean(10, p.isActive());
            ps.setInt(11, p.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update patient: " + e.getMessage(), e);
        }
    }

    public void setActive(int patientId, boolean active) {
        String sql = "UPDATE patients SET active = ? WHERE patient_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, patientId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to change patient status", e);
        }
    }

    private Patient map(ResultSet rs) throws SQLException {
        Date dob = rs.getDate("date_of_birth");
        Date reg = rs.getDate("registration_date");
        Patient p = new Patient(
                rs.getInt("patient_id"),
                rs.getString("patient_code"),
                rs.getString("full_name"),
                dob != null ? dob.toLocalDate() : null,
                rs.getInt("age"),
                rs.getString("gender"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("address"),
                rs.getString("emergency_contact"),
                rs.getString("blood_group"),
                reg != null ? reg.toLocalDate() : LocalDate.now(),
                rs.getBoolean("active"));
        int uid = rs.getInt("user_id");
        if (!rs.wasNull()) p.setUserId(uid);
        return p;
    }
}
