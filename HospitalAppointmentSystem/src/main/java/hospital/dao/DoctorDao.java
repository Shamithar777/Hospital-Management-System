package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.Doctor;
import hospital.model.DoctorLeave;
import hospital.model.DoctorSchedule;
import hospital.model.enums.LeaveStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class DoctorDao {
    private static final Logger logger = LoggerFactory.getLogger(DoctorDao.class);
    private final DatabaseManager db;

    public DoctorDao() {
        this(DatabaseManager.getInstance());
    }

    public DoctorDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Doctor> findAll(boolean activeOnly) {
        List<Doctor> list = new ArrayList<>();
        String sql = "SELECT d.*, dept.name AS dept_name FROM doctors d "
                + "JOIN departments dept ON d.department_id = dept.department_id "
                + (activeOnly ? "WHERE d.active = TRUE " : "")
                + "ORDER BY d.doctor_id";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            logger.error("Error listing doctors: {}", e.getMessage());
        }
        return list;
    }

    public List<Doctor> findByDepartment(int departmentId, boolean activeOnly) {
        List<Doctor> list = new ArrayList<>();
        String sql = "SELECT d.*, dept.name AS dept_name FROM doctors d "
                + "JOIN departments dept ON d.department_id = dept.department_id "
                + "WHERE d.department_id = ? "
                + (activeOnly ? "AND d.active = TRUE " : "")
                + "ORDER BY d.full_name";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing doctors by dept: {}", e.getMessage());
        }
        return list;
    }

    public Doctor findById(int id) {
        String sql = "SELECT d.*, dept.name AS dept_name FROM doctors d "
                + "JOIN departments dept ON d.department_id = dept.department_id WHERE d.doctor_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding doctor {}: {}", id, e.getMessage());
        }
        return null;
    }

    public Doctor findByName(String fullName) {
        String sql = "SELECT d.*, dept.name AS dept_name FROM doctors d "
                + "JOIN departments dept ON d.department_id = dept.department_id "
                + "WHERE LOWER(d.full_name) = LOWER(?) LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fullName.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding doctor {}: {}", fullName, e.getMessage());
        }
        return null;
    }

    public Doctor findByUserId(int userId) {
        String sql = "SELECT d.*, dept.name AS dept_name FROM doctors d "
                + "JOIN departments dept ON d.department_id = dept.department_id WHERE d.user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding doctor by userId {}: {}", userId, e.getMessage());
        }
        return null;
    }

    public String nextDoctorCode() {
        int max = 0;
        String sql = "SELECT doctor_code FROM doctors";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String c = rs.getString(1);
                if (c != null && c.startsWith("DOC")) {
                    try {
                        int n = Integer.parseInt(c.substring(3));
                        if (n > max) max = n;
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (SQLException e) {
            logger.error("Error generating doctor code: {}", e.getMessage());
        }
        return String.format("DOC%03d", max + 1);
    }

    public Doctor save(Doctor d) {
        String sql = "INSERT INTO doctors (doctor_code, user_id, full_name, specialization, department_id, "
                + "phone, email, qualification, experience_years, consultation_fee, appointment_duration_mins, "
                + "availability_status, joining_date, active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (d.getCode() == null || d.getCode().isEmpty()) d.setCode(nextDoctorCode());
            ps.setString(1, d.getCode());
            if (d.getUserId() != null) ps.setInt(2, d.getUserId()); else ps.setNull(2, Types.INTEGER);
            ps.setString(3, d.getFullName());
            ps.setString(4, d.getSpecialization());
            ps.setInt(5, d.getDepartmentId());
            ps.setString(6, d.getPhone());
            ps.setString(7, d.getEmail());
            ps.setString(8, d.getQualification());
            ps.setInt(9, d.getExperienceYears());
            ps.setBigDecimal(10, d.getConsultationFee() != null ? d.getConsultationFee() : new BigDecimal("500.00"));
            ps.setInt(11, d.getAppointmentDurationMins() > 0 ? d.getAppointmentDurationMins() : 30);
            ps.setString(12, d.getAvailabilityStatus() != null ? d.getAvailabilityStatus() : "AVAILABLE");
            ps.setDate(13, Date.valueOf(d.getJoiningDate() != null ? d.getJoiningDate() : LocalDate.now()));
            ps.setBoolean(14, d.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) d.setId(keys.getInt(1));
            }
            return d;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save doctor: " + e.getMessage(), e);
        }
    }

    public void update(Doctor d) {
        String sql = "UPDATE doctors SET full_name = ?, specialization = ?, department_id = ?, phone = ?, "
                + "email = ?, qualification = ?, experience_years = ?, consultation_fee = ?, "
                + "appointment_duration_mins = ?, availability_status = ?, active = ? WHERE doctor_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, d.getFullName());
            ps.setString(2, d.getSpecialization());
            ps.setInt(3, d.getDepartmentId());
            ps.setString(4, d.getPhone());
            ps.setString(5, d.getEmail());
            ps.setString(6, d.getQualification());
            ps.setInt(7, d.getExperienceYears());
            ps.setBigDecimal(8, d.getConsultationFee());
            ps.setInt(9, d.getAppointmentDurationMins());
            ps.setString(10, d.getAvailabilityStatus());
            ps.setBoolean(11, d.isActive());
            ps.setInt(12, d.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update doctor: " + e.getMessage(), e);
        }
    }

    public List<DoctorSchedule> getSchedules(int doctorId) {
        List<DoctorSchedule> list = new ArrayList<>();
        String sql = "SELECT * FROM doctor_schedules WHERE doctor_id = ? AND active = TRUE";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DoctorSchedule s = new DoctorSchedule();
                    s.setScheduleId(rs.getInt("schedule_id"));
                    s.setDoctorId(rs.getInt("doctor_id"));
                    s.setDayOfWeek(rs.getString("day_of_week"));
                    s.setStartTime(rs.getTime("start_time").toLocalTime());
                    s.setEndTime(rs.getTime("end_time").toLocalTime());
                    Time bs = rs.getTime("break_start");
                    Time be = rs.getTime("break_end");
                    if (bs != null) s.setBreakStart(bs.toLocalTime());
                    if (be != null) s.setBreakEnd(be.toLocalTime());
                    s.setActive(rs.getBoolean("active"));
                    list.add(s);
                }
            }
        } catch (SQLException e) {
            logger.error("Error getting doctor schedules: {}", e.getMessage());
        }
        return list;
    }

    public void saveSchedule(DoctorSchedule s) {
        String sql = "INSERT INTO doctor_schedules (doctor_id, day_of_week, start_time, end_time, break_start, break_end, active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, s.getDoctorId());
            ps.setString(2, s.getDayOfWeek().toUpperCase());
            ps.setTime(3, Time.valueOf(s.getStartTime()));
            ps.setTime(4, Time.valueOf(s.getEndTime()));
            if (s.getBreakStart() != null) ps.setTime(5, Time.valueOf(s.getBreakStart())); else ps.setNull(5, Types.TIME);
            if (s.getBreakEnd() != null) ps.setTime(6, Time.valueOf(s.getBreakEnd())); else ps.setNull(6, Types.TIME);
            ps.setBoolean(7, s.isActive());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save schedule", e);
        }
    }

    public boolean isDoctorWorkingOn(int doctorId, LocalDate date, LocalTime slotTime) {
        List<DoctorSchedule> schedules = getSchedules(doctorId);
        if (schedules.isEmpty()) return true; // default if no custom schedule configured
        String day = date.getDayOfWeek().name();
        for (DoctorSchedule s : schedules) {
            if (s.getDayOfWeek().equalsIgnoreCase(day)) {
                boolean withinHours = !slotTime.isBefore(s.getStartTime()) && slotTime.isBefore(s.getEndTime());
                boolean inBreak = s.getBreakStart() != null && s.getBreakEnd() != null
                        && !slotTime.isBefore(s.getBreakStart()) && slotTime.isBefore(s.getBreakEnd());
                return withinHours && !inBreak;
            }
        }
        return false;
    }

    public boolean isDoctorOnLeave(int doctorId, LocalDate date) {
        String sql = "SELECT COUNT(*) FROM doctor_leaves WHERE doctor_id = ? AND status = 'APPROVED' "
                + "AND ? BETWEEN start_date AND end_date";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, doctorId);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            logger.error("Error checking doctor leave: {}", e.getMessage());
            return false;
        }
    }

    public List<DoctorLeave> getLeaves(Integer doctorId) {
        List<DoctorLeave> list = new ArrayList<>();
        String sql = "SELECT l.*, d.full_name AS doctor_name FROM doctor_leaves l "
                + "JOIN doctors d ON l.doctor_id = d.doctor_id "
                + (doctorId != null ? "WHERE l.doctor_id = ? " : "")
                + "ORDER BY l.leave_id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (doctorId != null) ps.setInt(1, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DoctorLeave l = new DoctorLeave();
                    l.setLeaveId(rs.getInt("leave_id"));
                    l.setDoctorId(rs.getInt("doctor_id"));
                    l.setDoctorName(rs.getString("doctor_name"));
                    l.setStartDate(rs.getDate("start_date").toLocalDate());
                    l.setEndDate(rs.getDate("end_date").toLocalDate());
                    l.setReason(rs.getString("reason"));
                    l.setStatus(LeaveStatus.fromString(rs.getString("status")));
                    int ab = rs.getInt("approved_by");
                    if (!rs.wasNull()) l.setApprovedBy(ab);
                    list.add(l);
                }
            }
        } catch (SQLException e) {
            logger.error("Error listing doctor leaves: {}", e.getMessage());
        }
        return list;
    }

    public DoctorLeave saveLeave(DoctorLeave leave) {
        String sql = "INSERT INTO doctor_leaves (doctor_id, start_date, end_date, reason, status) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, leave.getDoctorId());
            ps.setDate(2, Date.valueOf(leave.getStartDate()));
            ps.setDate(3, Date.valueOf(leave.getEndDate()));
            ps.setString(4, leave.getReason());
            ps.setString(5, leave.getStatus().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) leave.setLeaveId(keys.getInt(1));
            }
            return leave;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save doctor leave", e);
        }
    }

    public void updateLeaveStatus(int leaveId, LeaveStatus status, int approvedBy) {
        String sql = "UPDATE doctor_leaves SET status = ?, approved_by = ? WHERE leave_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, approvedBy);
            ps.setInt(3, leaveId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update leave status", e);
        }
    }

    private Doctor map(ResultSet rs) throws SQLException {
        Date jd = rs.getDate("joining_date");
        Doctor d = new Doctor(
                rs.getInt("doctor_id"),
                rs.getString("doctor_code"),
                rs.getString("full_name"),
                rs.getString("specialization"),
                rs.getInt("department_id"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("qualification"),
                rs.getInt("experience_years"),
                rs.getBigDecimal("consultation_fee"),
                rs.getInt("appointment_duration_mins"),
                rs.getString("availability_status"),
                jd != null ? jd.toLocalDate() : LocalDate.now(),
                rs.getBoolean("active"));
        int uid = rs.getInt("user_id");
        if (!rs.wasNull()) d.setUserId(uid);
        d.setDepartmentName(rs.getString("dept_name"));
        return d;
    }
}
