package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.Appointment;
import hospital.model.enums.AppointmentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AppointmentDao {
    private static final Logger logger = LoggerFactory.getLogger(AppointmentDao.class);
    private final DatabaseManager db;

    public AppointmentDao() {
        this(DatabaseManager.getInstance());
    }

    public AppointmentDao(DatabaseManager db) {
        this.db = db;
    }

    public static String buildSlotKey(int doctorId, LocalDate date, String timeSlot) {
        return doctorId + "_" + date + "_" + timeSlot.trim().toUpperCase();
    }

    public String nextAppointmentCode() {
        int max = 0;
        String sql = "SELECT appointment_code FROM appointments";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String c = rs.getString(1);
                if (c != null && c.startsWith("APT")) {
                    try {
                        int n = Integer.parseInt(c.substring(3));
                        if (n > max) max = n;
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (SQLException e) {
            logger.error("Error generating appointment code: {}", e.getMessage());
        }
        return String.format("APT%03d", max + 1);
    }

    public boolean isSlotBooked(int doctorId, LocalDate date, String timeSlot, String ignoreCode) {
        String sql = "SELECT COUNT(*) FROM appointments WHERE doctor_id = ? AND appointment_date = ? "
                + "AND appointment_time = ? AND status NOT IN ('CANCELLED','RESCHEDULED','COMPLETED','NO_SHOW') "
                + (ignoreCode != null ? "AND appointment_code <> ?" : "");
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setDate(2, Date.valueOf(date));
            ps.setString(3, timeSlot);
            if (ignoreCode != null) ps.setString(4, ignoreCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            logger.error("Error checking slot: {}", e.getMessage());
            return true;
        }
    }

    /**
     * Books an appointment inside a JDBC transaction, enforcing the database-level active_slot_key
     * constraint so concurrent users cannot double-book the same doctor/date/slot.
     */
    public Appointment createTransactional(Appointment a, Integer actorUserId) {
        String insertSql = "INSERT INTO appointments (appointment_code, patient_id, doctor_id, department_id, "
                + "appointment_date, appointment_time, duration_mins, reason, status, priority, notes, "
                + "active_slot_key, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String histSql = "INSERT INTO appointment_status_history (appointment_id, old_status, new_status, changed_by, remarks) "
                + "VALUES (?, NULL, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (a.getAppointmentId() == null || a.getAppointmentId().isEmpty()) {
                    a.setAppointmentId(nextAppointmentCode());
                }
                AppointmentStatus st = a.getStatus() != null ? a.getStatus() : AppointmentStatus.BOOKED;
                String slotKey = st.releasesSlot() ? null : buildSlotKey(a.getDoctorDbId(), a.getAppointmentDate(), a.getTimeSlot());

                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, a.getAppointmentId());
                    ps.setInt(2, a.getPatientDbId());
                    ps.setInt(3, a.getDoctorDbId());
                    ps.setInt(4, a.getDepartmentDbId());
                    ps.setDate(5, Date.valueOf(a.getAppointmentDate()));
                    ps.setString(6, a.getTimeSlot());
                    ps.setInt(7, a.getDurationMins() > 0 ? a.getDurationMins() : 30);
                    ps.setString(8, a.getReason());
                    ps.setString(9, st.name());
                    ps.setString(10, a.getPriority() != null ? a.getPriority() : "NORMAL");
                    ps.setString(11, a.getNotes());
                    if (slotKey != null) ps.setString(12, slotKey); else ps.setNull(12, Types.VARCHAR);
                    if (actorUserId != null) ps.setInt(13, actorUserId); else ps.setNull(13, Types.INTEGER);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) a.setDbId(keys.getInt(1));
                    }
                }

                try (PreparedStatement hps = conn.prepareStatement(histSql)) {
                    hps.setInt(1, a.getDbId());
                    hps.setString(2, st.name());
                    if (actorUserId != null) hps.setInt(3, actorUserId); else hps.setNull(3, Types.INTEGER);
                    hps.setString(4, "Appointment created");
                    hps.executeUpdate();
                }

                conn.commit();
                return findByCode(a.getAppointmentId());
            } catch (SQLException ex) {
                conn.rollback();
                if (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("unique")) {
                    throw new IllegalStateException("Selected doctor and time slot is already booked.");
                }
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to book appointment: " + e.getMessage(), e);
        }
    }

    public Appointment rescheduleTransactional(String code, int newDoctorId, int newDepartmentId,
                                             LocalDate newDate, String newTimeSlot, String reason,
                                             Integer actorUserId) {
        String updateSql = "UPDATE appointments SET doctor_id = ?, department_id = ?, appointment_date = ?, "
                + "appointment_time = ?, reason = ?, status = 'RESCHEDULED', active_slot_key = ?, "
                + "last_modified = CURRENT_TIMESTAMP WHERE appointment_id = ?";
        String histSql = "INSERT INTO appointment_status_history (appointment_id, old_status, new_status, changed_by, remarks) "
                + "VALUES (?, ?, 'RESCHEDULED', ?, ?)";

        Appointment existing = findByCode(code);
        if (existing == null) throw new IllegalArgumentException("Appointment not found: " + code);

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String slotKey = buildSlotKey(newDoctorId, newDate, newTimeSlot);
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, newDoctorId);
                    ps.setInt(2, newDepartmentId);
                    ps.setDate(3, Date.valueOf(newDate));
                    ps.setString(4, newTimeSlot);
                    ps.setString(5, reason);
                    ps.setString(6, slotKey);
                    ps.setInt(7, existing.getDbId());
                    ps.executeUpdate();
                }
                try (PreparedStatement hps = conn.prepareStatement(histSql)) {
                    hps.setInt(1, existing.getDbId());
                    hps.setString(2, existing.getStatus().name());
                    if (actorUserId != null) hps.setInt(3, actorUserId); else hps.setNull(3, Types.INTEGER);
                    hps.setString(4, "Rescheduled to " + newDate + " " + newTimeSlot);
                    hps.executeUpdate();
                }
                conn.commit();
                return findByCode(code);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to reschedule appointment: " + e.getMessage(), e);
        }
    }

    public void updateStatusTransactional(String code, AppointmentStatus newStatus, String remarks, Integer actorUserId) {
        Appointment existing = findByCode(code);
        if (existing == null) throw new IllegalArgumentException("Appointment not found: " + code);

        String sql = "UPDATE appointments SET status = ?, active_slot_key = ?, last_modified = CURRENT_TIMESTAMP WHERE appointment_id = ?";
        String histSql = "INSERT INTO appointment_status_history (appointment_id, old_status, new_status, changed_by, remarks) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String slotKey = newStatus.releasesSlot() ? null
                        : buildSlotKey(existing.getDoctorDbId(), existing.getAppointmentDate(), existing.getTimeSlot());
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, newStatus.name());
                    if (slotKey != null) ps.setString(2, slotKey); else ps.setNull(2, Types.VARCHAR);
                    ps.setInt(3, existing.getDbId());
                    ps.executeUpdate();
                }
                try (PreparedStatement hps = conn.prepareStatement(histSql)) {
                    hps.setInt(1, existing.getDbId());
                    hps.setString(2, existing.getStatus().name());
                    hps.setString(3, newStatus.name());
                    if (actorUserId != null) hps.setInt(4, actorUserId); else hps.setNull(4, Types.INTEGER);
                    hps.setString(5, remarks);
                    hps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update appointment status: " + e.getMessage(), e);
        }
    }

    private static final String BASE_SELECT =
            "SELECT a.*, p.patient_code, p.full_name AS patient_name, p.age, p.gender, p.phone, "
            + "d.full_name AS doctor_name, dept.name AS dept_name "
            + "FROM appointments a "
            + "JOIN patients p ON a.patient_id = p.patient_id "
            + "JOIN doctors d ON a.doctor_id = d.doctor_id "
            + "JOIN departments dept ON a.department_id = dept.department_id ";

    public Appointment findByCode(String code) {
        if (code == null) return null;
        String sql = BASE_SELECT + "WHERE UPPER(a.appointment_code) = UPPER(?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding appointment {}: {}", code, e.getMessage());
        }
        return null;
    }

    public List<Appointment> findAll() {
        List<Appointment> list = new ArrayList<>();
        String sql = BASE_SELECT + "ORDER BY a.appointment_date DESC, a.appointment_id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            logger.error("Error listing appointments: {}", e.getMessage());
        }
        return list;
    }

    public List<Appointment> findByDoctorAndDate(int doctorId, LocalDate date) {
        List<Appointment> list = new ArrayList<>();
        String sql = BASE_SELECT + "WHERE a.doctor_id = ? AND a.appointment_date = ? ORDER BY a.appointment_time";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing doctor appointments: {}", e.getMessage());
        }
        return list;
    }

    public List<Appointment> findByPatientId(int patientId) {
        List<Appointment> list = new ArrayList<>();
        String sql = BASE_SELECT + "WHERE a.patient_id = ? ORDER BY a.appointment_date DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing patient appointments: {}", e.getMessage());
        }
        return list;
    }

    public List<Appointment> search(String query) {
        if (query == null || query.trim().isEmpty()) return findAll();
        List<Appointment> list = new ArrayList<>();
        String q = "%" + query.trim().toLowerCase() + "%";
        String sql = BASE_SELECT + "WHERE LOWER(a.appointment_code) LIKE ? OR LOWER(p.patient_code) LIKE ? "
                + "OR LOWER(p.full_name) LIKE ? OR LOWER(p.phone) LIKE ? "
                + "OR LOWER(d.full_name) LIKE ? OR LOWER(dept.name) LIKE ? "
                + "ORDER BY a.appointment_date DESC, a.appointment_id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 6; i++) ps.setString(i, q);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error searching appointments: {}", e.getMessage());
        }
        return list;
    }

    private Appointment map(ResultSet rs) throws SQLException {
        Appointment a = new Appointment();
        a.setDbId(rs.getInt("appointment_id"));
        a.setAppointmentId(rs.getString("appointment_code"));
        a.setPatientDbId(rs.getInt("patient_id"));
        a.setPatientId(rs.getString("patient_code"));
        a.setPatientName(rs.getString("patient_name"));
        a.setAge(rs.getInt("age"));
        a.setGender(rs.getString("gender"));
        a.setPhone(rs.getString("phone"));
        a.setDoctorDbId(rs.getInt("doctor_id"));
        a.setDoctor(rs.getString("doctor_name"));
        a.setDepartmentDbId(rs.getInt("department_id"));
        a.setDepartment(rs.getString("dept_name"));
        Date ad = rs.getDate("appointment_date");
        if (ad != null) a.setAppointmentDate(ad.toLocalDate());
        a.setTimeSlot(rs.getString("appointment_time"));
        a.setDurationMins(rs.getInt("duration_mins"));
        a.setReason(rs.getString("reason"));
        a.setStatus(AppointmentStatus.fromString(rs.getString("status")));
        a.setPriority(rs.getString("priority"));
        a.setNotes(rs.getString("notes"));
        Timestamp bd = rs.getTimestamp("booking_date");
        if (bd != null) a.setBookingDate(bd.toLocalDateTime());
        Timestamp lm = rs.getTimestamp("last_modified");
        if (lm != null) a.setLastModified(lm.toLocalDateTime());
        return a;
    }
}
