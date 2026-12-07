package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.User;
import hospital.model.enums.RoleType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class UserDao {
    private static final Logger logger = LoggerFactory.getLogger(UserDao.class);
    private final DatabaseManager db;

    public UserDao() {
        this(DatabaseManager.getInstance());
    }

    public UserDao(DatabaseManager db) {
        this.db = db;
    }

    public User findByUsername(String username) {
        String sql = "SELECT u.user_id, u.username, u.password_hash, u.full_name, u.email, u.phone, "
                + "u.active, u.failed_attempts, u.locked_until, u.last_login, r.role_name "
                + "FROM users u "
                + "LEFT JOIN user_roles ur ON u.user_id = ur.user_id "
                + "LEFT JOIN roles r ON ur.role_id = r.role_id "
                + "WHERE LOWER(u.username) = LOWER(?) LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        } catch (SQLException e) {
            logger.error("Error finding user {}: {}", username, e.getMessage());
        }
        return null;
    }

    public List<User> findAll() {
        List<User> users = new ArrayList<>();
        String sql = "SELECT u.user_id, u.username, u.password_hash, u.full_name, u.email, u.phone, "
                + "u.active, u.failed_attempts, u.locked_until, u.last_login, r.role_name "
                + "FROM users u "
                + "LEFT JOIN user_roles ur ON u.user_id = ur.user_id "
                + "LEFT JOIN roles r ON ur.role_id = r.role_id "
                + "ORDER BY u.user_id";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(mapUser(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing users: {}", e.getMessage());
        }
        return users;
    }

    public User createUser(User user, RoleType role) {
        String insertUser = "INSERT INTO users (username, password_hash, full_name, email, phone, active) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        String findRole = "SELECT role_id FROM roles WHERE role_name = ?";
        String insertRole = "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)";

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(insertUser, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, user.getUsername());
                    ps.setString(2, user.getPasswordHash());
                    ps.setString(3, user.getFullName());
                    ps.setString(4, user.getEmail());
                    ps.setString(5, user.getPhone());
                    ps.setBoolean(6, user.isActive());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) user.setUserId(keys.getInt(1));
                    }
                }
                int roleId = -1;
                try (PreparedStatement ps = conn.prepareStatement(findRole)) {
                    ps.setString(1, role.name());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) roleId = rs.getInt(1);
                    }
                }
                if (roleId > 0) {
                    try (PreparedStatement ps = conn.prepareStatement(insertRole)) {
                        ps.setInt(1, user.getUserId());
                        ps.setInt(2, roleId);
                        ps.executeUpdate();
                    }
                }
                user.setRole(role);
                conn.commit();
                return user;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create user: " + e.getMessage(), e);
        }
    }

    public void updateLockState(int userId, int failedAttempts, LocalDateTime lockedUntil) {
        String sql = "UPDATE users SET failed_attempts = ?, locked_until = ? WHERE user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, failedAttempts);
            if (lockedUntil != null) ps.setTimestamp(2, Timestamp.valueOf(lockedUntil));
            else ps.setNull(2, Types.TIMESTAMP);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("Failed to update lock state: {}", e.getMessage());
        }
    }

    public void updateLastLogin(int userId) {
        String sql = "UPDATE users SET failed_attempts = 0, locked_until = NULL, last_login = CURRENT_TIMESTAMP WHERE user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("Failed to update last login: {}", e.getMessage());
        }
    }

    public void updatePassword(int userId, String newHash) {
        String sql = "UPDATE users SET password_hash = ? WHERE user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update password", e);
        }
    }

    public void setActive(int userId, boolean active) {
        String sql = "UPDATE users SET active = ? WHERE user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update user active state", e);
        }
    }

    public void recordLoginHistory(Integer userId, String username, boolean success, String remarks) {
        String sql = "INSERT INTO login_history (user_id, username, success, ip_or_host, remarks) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) ps.setInt(1, userId); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, username);
            ps.setBoolean(3, success);
            ps.setString(4, "localhost-desktop");
            ps.setString(5, remarks);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.error("Failed to record login history: {}", e.getMessage());
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.setUserId(rs.getInt("user_id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPhone(rs.getString("phone"));
        u.setActive(rs.getBoolean("active"));
        u.setFailedAttempts(rs.getInt("failed_attempts"));
        Timestamp locked = rs.getTimestamp("locked_until");
        if (locked != null) u.setLockedUntil(locked.toLocalDateTime());
        Timestamp last = rs.getTimestamp("last_login");
        if (last != null) u.setLastLogin(last.toLocalDateTime());
        u.setRole(RoleType.fromString(rs.getString("role_name")));
        return u;
    }
}
