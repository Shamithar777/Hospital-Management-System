package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class NotificationDao {
    private static final Logger logger = LoggerFactory.getLogger(NotificationDao.class);
    private final DatabaseManager db;

    public NotificationDao() {
        this(DatabaseManager.getInstance());
    }

    public NotificationDao(DatabaseManager db) {
        this.db = db;
    }

    public void create(Integer userId, String category, String title, String message) {
        String sql = "INSERT INTO notifications (user_id, category, title, message, is_read) VALUES (?, ?, ?, ?, FALSE)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) ps.setInt(1, userId); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, category);
            ps.setString(3, title);
            ps.setString(4, message);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("Error creating notification: {}", e.getMessage());
        }
    }

    public List<Notification> findForUser(Integer userId, boolean unreadOnly) {
        List<Notification> list = new ArrayList<>();
        String sql = "SELECT * FROM notifications WHERE (user_id IS NULL OR user_id = ?) "
                + (unreadOnly ? "AND is_read = FALSE " : "")
                + "ORDER BY notification_id DESC LIMIT 100";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId != null ? userId : -1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Notification n = new Notification();
                    n.setNotificationId(rs.getInt("notification_id"));
                    int uid = rs.getInt("user_id");
                    n.setUserId(rs.wasNull() ? null : uid);
                    n.setCategory(rs.getString("category"));
                    n.setTitle(rs.getString("title"));
                    n.setMessage(rs.getString("message"));
                    n.setRead(rs.getBoolean("is_read"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) n.setCreatedAt(ts.toLocalDateTime());
                    list.add(n);
                }
            }
        } catch (SQLException e) {
            logger.error("Error listing notifications: {}", e.getMessage());
        }
        return list;
    }

    public int countUnread(Integer userId) {
        String sql = "SELECT COUNT(*) FROM notifications WHERE (user_id IS NULL OR user_id = ?) AND is_read = FALSE";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId != null ? userId : -1);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            return 0;
        }
    }

    public void markAsRead(int notificationId) {
        String sql = "UPDATE notifications SET is_read = TRUE WHERE notification_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, notificationId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    public void markAllAsRead(Integer userId) {
        String sql = "UPDATE notifications SET is_read = TRUE WHERE user_id IS NULL OR user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId != null ? userId : -1);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }
}
