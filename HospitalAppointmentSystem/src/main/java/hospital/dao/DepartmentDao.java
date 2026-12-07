package hospital.dao;

import hospital.db.DatabaseManager;
import hospital.model.Department;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DepartmentDao {
    private static final Logger logger = LoggerFactory.getLogger(DepartmentDao.class);
    private final DatabaseManager db;

    public DepartmentDao() {
        this(DatabaseManager.getInstance());
    }

    public DepartmentDao(DatabaseManager db) {
        this.db = db;
    }

    public List<Department> findAll(boolean activeOnly) {
        List<Department> list = new ArrayList<>();
        String sql = "SELECT department_id, name, description, default_fee, active FROM departments "
                + (activeOnly ? "WHERE active = TRUE " : "")
                + "ORDER BY name";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        } catch (SQLException e) {
            logger.error("Error listing departments: {}", e.getMessage());
        }
        return list;
    }

    public Department findById(int id) {
        String sql = "SELECT department_id, name, description, default_fee, active FROM departments WHERE department_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding department {}: {}", id, e.getMessage());
        }
        return null;
    }

    public Department findByName(String name) {
        String sql = "SELECT department_id, name, description, default_fee, active FROM departments WHERE LOWER(name) = LOWER(?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            logger.error("Error finding department {}: {}", name, e.getMessage());
        }
        return null;
    }

    public Department save(Department dept) {
        String sql = "INSERT INTO departments (name, description, default_fee, active) VALUES (?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, dept.getName());
            ps.setString(2, dept.getDescription());
            ps.setBigDecimal(3, dept.getDefaultFee() != null ? dept.getDefaultFee() : new BigDecimal("500.00"));
            ps.setBoolean(4, dept.isActive());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) dept.setDepartmentId(keys.getInt(1));
            }
            return dept;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create department: " + e.getMessage(), e);
        }
    }

    public void update(Department dept) {
        String sql = "UPDATE departments SET name = ?, description = ?, default_fee = ?, active = ? WHERE department_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dept.getName());
            ps.setString(2, dept.getDescription());
            ps.setBigDecimal(3, dept.getDefaultFee());
            ps.setBoolean(4, dept.isActive());
            ps.setInt(5, dept.getDepartmentId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update department: " + e.getMessage(), e);
        }
    }

    private Department map(ResultSet rs) throws SQLException {
        return new Department(
                rs.getInt("department_id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBigDecimal("default_fee"),
                rs.getBoolean("active"));
    }
}
