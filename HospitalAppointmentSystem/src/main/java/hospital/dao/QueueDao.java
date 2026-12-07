package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.QueueToken;
import hospital.model.enums.QueueStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class QueueDao {
    private static final Logger logger = LoggerFactory.getLogger(QueueDao.class);
    private final DatabaseManager db;

    public QueueDao() {
        this(DatabaseManager.getInstance());
    }

    public QueueDao(DatabaseManager db) {
        this.db = db;
    }

    public String nextTokenNumber(LocalDate date) {
        String sql = "SELECT COUNT(*) FROM queue_tokens WHERE token_date = ?";
        int count = 0;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) count = rs.getInt(1);
            }
        } catch (SQLException e) {
            logger.error("Error counting queue tokens: {}", e.getMessage());
        }
        return String.format("T-%03d", count + 1);
    }

    public QueueToken issueToken(QueueToken token) {
        String sql = "INSERT INTO queue_tokens (token_number, token_date, appointment_id, patient_id, "
                + "doctor_id, department_id, priority, status, estimated_wait_mins) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            LocalDate date = token.getTokenDate() != null ? token.getTokenDate() : LocalDate.now();
            if (token.getTokenNumber() == null || token.getTokenNumber().isEmpty()) {
                token.setTokenNumber(nextTokenNumber(date));
            }
            ps.setString(1, token.getTokenNumber());
            ps.setDate(2, Date.valueOf(date));
            if (token.getAppointmentId() != null) ps.setInt(3, token.getAppointmentId());
            else ps.setNull(3, Types.INTEGER);
            ps.setInt(4, token.getPatientId());
            ps.setInt(5, token.getDoctorId());
            ps.setInt(6, token.getDepartmentId());
            ps.setString(7, token.getPriority() != null ? token.getPriority() : "NORMAL");
            ps.setString(8, token.getStatus().name());
            ps.setInt(9, token.getEstimatedWaitMins());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) token.setTokenId(keys.getInt(1));
            }
            return token;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to issue queue token: " + e.getMessage(), e);
        }
    }

    public List<QueueToken> findByDate(LocalDate date) {
        List<QueueToken> list = new ArrayList<>();
        String sql = "SELECT q.*, p.full_name AS patient_name, p.patient_code, d.full_name AS doctor_name, "
                + "dept.name AS dept_name, a.appointment_code "
                + "FROM queue_tokens q "
                + "JOIN patients p ON q.patient_id = p.patient_id "
                + "JOIN doctors d ON q.doctor_id = d.doctor_id "
                + "JOIN departments dept ON q.department_id = dept.department_id "
                + "LEFT JOIN appointments a ON q.appointment_id = a.appointment_id "
                + "WHERE q.token_date = ? "
                + "ORDER BY CASE WHEN q.priority = 'URGENT' THEN 0 ELSE 1 END, q.token_id ASC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing queue tokens: {}", e.getMessage());
        }
        return list;
    }

    public void updateStatus(int tokenId, QueueStatus status) {
        String extra = "";
        if (status == QueueStatus.CALLED || status == QueueStatus.IN_CONSULTATION) {
            extra = ", called_at = COALESCE(called_at, CURRENT_TIMESTAMP)";
        } else if (status == QueueStatus.COMPLETED || status == QueueStatus.SKIPPED) {
            extra = ", completed_at = CURRENT_TIMESTAMP";
        }
        String sql = "UPDATE queue_tokens SET status = ?" + extra + " WHERE token_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, tokenId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update queue status", e);
        }
    }

    private QueueToken map(ResultSet rs) throws SQLException {
        QueueToken t = new QueueToken();
        t.setTokenId(rs.getInt("token_id"));
        t.setTokenNumber(rs.getString("token_number"));
        t.setTokenDate(rs.getDate("token_date").toLocalDate());
        int aid = rs.getInt("appointment_id");
        t.setAppointmentId(rs.wasNull() ? null : aid);
        t.setAppointmentCode(rs.getString("appointment_code"));
        t.setPatientId(rs.getInt("patient_id"));
        t.setPatientName(rs.getString("patient_name"));
        t.setPatientCode(rs.getString("patient_code"));
        t.setDoctorId(rs.getInt("doctor_id"));
        t.setDoctorName(rs.getString("doctor_name"));
        t.setDepartmentId(rs.getInt("department_id"));
        t.setDepartmentName(rs.getString("dept_name"));
        t.setPriority(rs.getString("priority"));
        t.setStatus(QueueStatus.fromString(rs.getString("status")));
        t.setEstimatedWaitMins(rs.getInt("estimated_wait_mins"));
        Timestamp ci = rs.getTimestamp("checked_in_at");
        if (ci != null) t.setCheckedInAt(ci.toLocalDateTime());
        Timestamp ca = rs.getTimestamp("called_at");
        if (ca != null) t.setCalledAt(ca.toLocalDateTime());
        Timestamp co = rs.getTimestamp("completed_at");
        if (co != null) t.setCompletedAt(co.toLocalDateTime());
        return t;
    }
}
