package hospital.dao;

import hospital.db.DatabaseManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class SettingsDao {
    private static final Logger logger = LoggerFactory.getLogger(SettingsDao.class);
    private final DatabaseManager db;

    public SettingsDao() {
        this(DatabaseManager.getInstance());
    }

    public SettingsDao(DatabaseManager db) {
        this.db = db;
    }

    public Map<String, String> getAll() {
        Map<String, String> map = new LinkedHashMap<>();
        String sql = "SELECT setting_key, setting_value FROM system_settings ORDER BY setting_key";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString(1), rs.getString(2));
            }
        } catch (SQLException e) {
            logger.error("Error loading settings: {}", e.getMessage());
        }
        return map;
    }

    public String get(String key, String defaultValue) {
        String sql = "SELECT setting_value FROM system_settings WHERE setting_key = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString(1);
            }
        } catch (SQLException ignored) {}
        return defaultValue;
    }

    public void set(String key, String value) {
        String updateSql = "UPDATE system_settings SET setting_value = ?, updated_at = CURRENT_TIMESTAMP WHERE setting_key = ?";
        String insertSql = "INSERT INTO system_settings (setting_key, setting_value) VALUES (?, ?)";
        try (Connection conn = db.getConnection()) {
            try (PreparedStatement ups = conn.prepareStatement(updateSql)) {
                ups.setString(1, value);
                ups.setString(2, key);
                if (ups.executeUpdate() == 0) {
                    try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                        ins.setString(1, key);
                        ins.setString(2, value);
                        ins.executeUpdate();
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save setting " + key, e);
        }
    }
}
