package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.AuditLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AuditLogDao {
    private static final Logger logger = LoggerFactory.getLogger(AuditLogDao.class);
    private final DatabaseManager db;

    public AuditLogDao() {
        this(DatabaseManager.getInstance());
    }

    public AuditLogDao(DatabaseManager db) {
        this.db = db;
    }

    public void log(Integer userId, String username, String action, String entityType,
                    String entityId, String description) {
        String sql = "INSERT INTO audit_logs (user_id, username, action, entity_type, entity_id, description) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) ps.setInt(1, userId); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, username != null ? username : "SYSTEM");
            ps.setString(3, action);
            ps.setString(4, entityType);
            ps.setString(5, entityId);
            ps.setString(6, description);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("Failed to write audit log: {}", e.getMessage());
        }
    }

    public List<AuditLog> findRecent(int limit) {
        List<AuditLog> list = new ArrayList<>();
        String sql = "SELECT audit_id, user_id, username, action, entity_type, entity_id, description, created_at "
                + "FROM audit_logs ORDER BY audit_id DESC LIMIT ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AuditLog a = new AuditLog();
                    a.setAuditId(rs.getInt("audit_id"));
                    int uid = rs.getInt("user_id");
                    a.setUserId(rs.wasNull() ? null : uid);
                    a.setUsername(rs.getString("username"));
                    a.setAction(rs.getString("action"));
                    a.setEntityType(rs.getString("entity_type"));
                    a.setEntityId(rs.getString("entity_id"));
                    a.setDescription(rs.getString("description"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) a.setCreatedAt(ts.toLocalDateTime());
                    list.add(a);
                }
            }
        } catch (SQLException e) {
            logger.error("Failed to query audit logs: {}", e.getMessage());
        }
        return list;
    }
}
