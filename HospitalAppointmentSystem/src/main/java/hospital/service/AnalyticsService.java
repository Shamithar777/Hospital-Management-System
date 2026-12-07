package hospital.service;

import hospital.db.DatabaseManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Provides real database-backed KPIs, trend series, and explainable statistical forecasts
 * (moving average + simple linear trend). Clearly labels forecasts as statistical estimates.
 */
public class AnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private final DatabaseManager db;

    public AnalyticsService() {
        this(DatabaseManager.getInstance());
    }

    public AnalyticsService(DatabaseManager db) {
        this.db = db;
    }

    public static class DashboardStats {
        public int totalPatients;
        public int totalDoctors;
        public int availableDoctors;
        public int totalDepartments;
        public int totalAppointments;
        public int todayAppointments;
        public int completedAppointments;
        public int cancelledAppointments;
        public int waitingPatients;
        public BigDecimal todayRevenue = BigDecimal.ZERO;
        public BigDecimal totalRevenue = BigDecimal.ZERO;
        public double avgWaitMins;
    }

    public static class ForecastResult {
        public double predictedNext7DaysDailyAvg;
        public double confidencePercent;
        public String trendDirection;
        public String explanation;
    }

    public DashboardStats getDashboardStats(LocalDate fromDate, LocalDate toDate) {
        DashboardStats s = new DashboardStats();
        try (Connection conn = db.getConnection()) {
            s.totalPatients = queryInt(conn, "SELECT COUNT(*) FROM patients WHERE active = TRUE");
            s.totalDoctors = queryInt(conn, "SELECT COUNT(*) FROM doctors WHERE active = TRUE");
            s.availableDoctors = queryInt(conn, "SELECT COUNT(*) FROM doctors WHERE active = TRUE AND availability_status = 'AVAILABLE'");
            s.totalDepartments = queryInt(conn, "SELECT COUNT(*) FROM departments WHERE active = TRUE");

            String dateClause = (fromDate != null && toDate != null)
                    ? " WHERE appointment_date BETWEEN ? AND ?" : "";
            s.totalAppointments = queryIntWithDates(conn, "SELECT COUNT(*) FROM appointments" + dateClause, fromDate, toDate);
            s.completedAppointments = queryIntWithDates(conn,
                    "SELECT COUNT(*) FROM appointments" + (dateClause.isEmpty() ? " WHERE " : dateClause + " AND ") + "status = 'COMPLETED'",
                    fromDate, toDate);
            s.cancelledAppointments = queryIntWithDates(conn,
                    "SELECT COUNT(*) FROM appointments" + (dateClause.isEmpty() ? " WHERE " : dateClause + " AND ") + "status = 'CANCELLED'",
                    fromDate, toDate);

            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM appointments WHERE appointment_date = ?")) {
                ps.setDate(1, Date.valueOf(LocalDate.now()));
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) s.todayAppointments = rs.getInt(1); }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*), COALESCE(AVG(estimated_wait_mins), 0) FROM queue_tokens WHERE token_date = ? AND status IN ('WAITING','CALLED')")) {
                ps.setDate(1, Date.valueOf(LocalDate.now()));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        s.waitingPatients = rs.getInt(1);
                        s.avgWaitMins = rs.getDouble(2);
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE status = 'COMPLETED' AND CAST(paid_at AS DATE) = ?")) {
                ps.setDate(1, Date.valueOf(LocalDate.now()));
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) s.todayRevenue = rs.getBigDecimal(1); }
            }
            try (PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(SUM(paid_amount), 0) FROM invoices");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) s.totalRevenue = rs.getBigDecimal(1);
            }
        } catch (SQLException e) {
            log.error("Error computing dashboard stats: {}", e.getMessage());
        }
        return s;
    }

    public Map<String, Integer> getAppointmentsByDepartment(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT dept.name, COUNT(*) AS cnt FROM appointments a "
                + "JOIN departments dept ON a.department_id = dept.department_id "
                + (fromDate != null && toDate != null ? "WHERE a.appointment_date BETWEEN ? AND ? " : "")
                + "GROUP BY dept.name ORDER BY cnt DESC";
        return queryGroupCounts(sql, fromDate, toDate);
    }

    public Map<String, Integer> getAppointmentsByDoctor(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT d.full_name, COUNT(*) AS cnt FROM appointments a "
                + "JOIN doctors d ON a.doctor_id = d.doctor_id "
                + (fromDate != null && toDate != null ? "WHERE a.appointment_date BETWEEN ? AND ? " : "")
                + "GROUP BY d.full_name ORDER BY cnt DESC";
        return queryGroupCounts(sql, fromDate, toDate);
    }

    public Map<String, Integer> getAppointmentsByStatus(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT status, COUNT(*) AS cnt FROM appointments "
                + (fromDate != null && toDate != null ? "WHERE appointment_date BETWEEN ? AND ? " : "")
                + "GROUP BY status ORDER BY cnt DESC";
        return queryGroupCounts(sql, fromDate, toDate);
    }

    public Map<String, Integer> getPeakBookingHours() {
        String sql = "SELECT appointment_time, COUNT(*) AS cnt FROM appointments GROUP BY appointment_time ORDER BY cnt DESC";
        return queryGroupCounts(sql, null, null);
    }

    public Map<String, Integer> getDailyTrends(int daysBack) {
        Map<String, Integer> map = new LinkedHashMap<>();
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(daysBack - 1);
        for (int i = 0; i < daysBack; i++) {
            map.put(start.plusDays(i).toString(), 0);
        }
        String sql = "SELECT appointment_date, COUNT(*) AS cnt FROM appointments "
                + "WHERE appointment_date BETWEEN ? AND ? GROUP BY appointment_date ORDER BY appointment_date";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(end));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getDate(1).toLocalDate().toString(), rs.getInt(2));
                }
            }
        } catch (SQLException e) {
            log.error("Error computing daily trends: {}", e.getMessage());
        }
        return map;
    }

    public Map<String, BigDecimal> getDailyRevenueTrends(int daysBack) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(daysBack - 1);
        for (int i = 0; i < daysBack; i++) {
            map.put(start.plusDays(i).toString(), BigDecimal.ZERO);
        }
        String sql = "SELECT CAST(paid_at AS DATE) AS d, COALESCE(SUM(amount), 0) AS rev "
                + "FROM payments WHERE status = 'COMPLETED' AND CAST(paid_at AS DATE) BETWEEN ? AND ? "
                + "GROUP BY CAST(paid_at AS DATE) ORDER BY d";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(end));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date d = rs.getDate(1);
                    if (d != null) {
                        map.put(d.toLocalDate().toString(), rs.getBigDecimal(2));
                    }
                }
            }
        } catch (SQLException e) {
            log.error("Error computing revenue trends: {}", e.getMessage());
        }
        return map;
    }

    public Map<String, Integer> getPatientRegistrationTrends(int daysBack) {
        Map<String, Integer> map = new LinkedHashMap<>();
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(daysBack - 1);
        for (int i = 0; i < daysBack; i++) {
            map.put(start.plusDays(i).toString(), 0);
        }
        String sql = "SELECT registration_date, COUNT(*) AS cnt FROM patients "
                + "WHERE registration_date BETWEEN ? AND ? GROUP BY registration_date ORDER BY registration_date";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(end));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date d = rs.getDate(1);
                    if (d != null) {
                        map.put(d.toLocalDate().toString(), rs.getInt(2));
                    }
                }
            }
        } catch (SQLException e) {
            log.error("Error computing registration trends: {}", e.getMessage());
        }
        return map;
    }

    /**
     * Computes an explainable statistical demand forecast using a 14-day moving average
     * and simple linear trend slope. Not machine learning.
     */
    public ForecastResult computeDemandForecast() {
        Map<String, Integer> series = getDailyTrends(14);
        double[] y = series.values().stream().mapToDouble(Integer::doubleValue).toArray();
        int n = y.length;
        double sum = 0;
        for (double v : y) sum += v;
        double avg = n > 0 ? sum / n : 0;

        // Simple least-squares slope
        double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
        for (int i = 0; i < n; i++) {
            sumX += i;
            sumY += y[i];
            sumXY += i * y[i];
            sumXX += i * i;
        }
        double denom = (n * sumXX - sumX * sumX);
        double slope = denom == 0 ? 0 : (n * sumXY - sumX * sumY) / denom;
        double predicted = Math.max(0, avg + slope * 3.5);

        double variance = 0;
        for (double v : y) variance += Math.pow(v - avg, 2);
        double stdDev = n > 0 ? Math.sqrt(variance / n) : 0;
        double cv = avg > 0 ? Math.min(1.0, stdDev / avg) : 1.0;
        double confidence = Math.round((1.0 - cv * 0.55) * 1000.0) / 10.0;

        ForecastResult r = new ForecastResult();
        r.predictedNext7DaysDailyAvg = Math.round(predicted * 10.0) / 10.0;
        r.confidencePercent = Math.max(35.0, Math.min(92.0, confidence));
        r.trendDirection = slope > 0.15 ? "UPWARD" : (slope < -0.15 ? "DOWNWARD" : "STABLE");
        r.explanation = String.format(
                "Statistical estimate (14-day moving average = %.1f/day, linear slope = %+.2f/day). "
                + "Projected next-7-day average: %.1f appointments/day (confidence %.1f%%).",
                avg, slope, r.predictedNext7DaysDailyAvg, r.confidencePercent);
        return r;
    }

    private Map<String, Integer> queryGroupCounts(String sql, LocalDate fromDate, LocalDate toDate) {
        Map<String, Integer> map = new LinkedHashMap<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (fromDate != null && toDate != null) {
                ps.setDate(1, Date.valueOf(fromDate));
                ps.setDate(2, Date.valueOf(toDate));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getString(1), rs.getInt(2));
                }
            }
        } catch (SQLException e) {
            log.error("Analytics query error: {}", e.getMessage());
        }
        return map;
    }

    private int queryInt(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private int queryIntWithDates(Connection conn, String sql, LocalDate from, LocalDate to) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (from != null && to != null) {
                ps.setDate(1, Date.valueOf(from));
                ps.setDate(2, Date.valueOf(to));
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }
}
