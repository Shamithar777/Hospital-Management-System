package hospital.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Centralized JDBC Connection Pool manager (Singleton pattern) using HikariCP.
 * Supports MySQL 8 primary database with automatic H2 (MySQL-mode) embedded fallback
 * so the application runs seamlessly on any Windows workstation.
 */
public class DatabaseManager {
    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);
    private static DatabaseManager instance;

    private HikariDataSource dataSource;
    private boolean mysqlActive;
    private String activeJdbcUrl;

    private DatabaseManager() {
        initializeFromProperties();
    }

    private DatabaseManager(String testJdbcUrl, String user, String pass) {
        initPool(testJdbcUrl, user, pass, false);
        runSchema();
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    /** Replaces the singleton with an isolated in-memory database for JUnit 5 tests. */
    public static synchronized DatabaseManager initForTest(String jdbcUrl) {
        if (instance != null && instance.dataSource != null && !instance.dataSource.isClosed()) {
            instance.dataSource.close();
        }
        instance = new DatabaseManager(jdbcUrl, "sa", "");
        return instance;
    }

    private void initializeFromProperties() {
        Properties props = new Properties();
        try (InputStream is = getClass().getResourceAsStream("/db.properties")) {
            if (is != null) {
                props.load(is);
            }
        } catch (IOException e) {
            log.warn("Could not load db.properties, using defaults: {}", e.getMessage());
        }

        String mode = props.getProperty("db.mode", "auto").trim().toLowerCase();
        String mysqlUrl = props.getProperty("db.mysql.url",
                "jdbc:mysql://localhost:3306/hams_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        String mysqlUser = props.getProperty("db.mysql.user", "root");
        String mysqlPass = props.getProperty("db.mysql.password", "root");

        String h2Url = props.getProperty("db.h2.url",
                "jdbc:h2:file:./data/hams_db;MODE=MySQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE");
        String h2User = props.getProperty("db.h2.user", "sa");
        String h2Pass = props.getProperty("db.h2.password", "");

        if ("mysql".equals(mode)) {
            initPool(mysqlUrl, mysqlUser, mysqlPass, true);
        } else if ("h2".equals(mode)) {
            initPool(h2Url, h2User, h2Pass, false);
        } else {
            try {
                initPool(mysqlUrl, mysqlUser, mysqlPass, true);
                log.info("Connected to MySQL 8 database.");
            } catch (Exception ex) {
                log.info("MySQL 8 not reachable ({}). Using embedded H2 (MySQL-mode) at ./data/hams_db",
                        ex.getMessage());
                initPool(h2Url, h2User, h2Pass, false);
            }
        }
        runSchema();
    }

    private void initPool(String jdbcUrl, String user, String pass, boolean isMysql) {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName(isMysql ? "com.mysql.cj.jdbc.Driver" : "org.h2.Driver");
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(user);
        config.setPassword(pass);
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(isMysql ? 2500 : 10000);
        config.setPoolName("HAMS-Pool");
        if (isMysql) {
            config.addDataSourceProperty("cachePrepStmts", "true");
            config.addDataSourceProperty("prepStmtCacheSize", "250");
        }
        this.dataSource = new HikariDataSource(config);
        this.mysqlActive = isMysql;
        this.activeJdbcUrl = jdbcUrl;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public boolean isMysqlActive() {
        return mysqlActive;
    }

    public String getActiveJdbcUrl() {
        return activeJdbcUrl;
    }

    public String getEngineLabel() {
        return mysqlActive ? "MySQL 8" : "H2 Embedded (MySQL Mode)";
    }

    public boolean isHealthy() {
        try (Connection c = getConnection()) {
            return c != null && c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    public void runSchema() {
        runSqlResource("/db/schema.sql");
    }

    public void runSqlResource(String resourcePath) {
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalStateException("Missing SQL resource: " + resourcePath);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("--")) continue;
                    sb.append(line).append('\n');
                }
            }
            String[] statements = sb.toString().split(";");
            try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
                for (String sql : statements) {
                    String s = sql.trim();
                    if (!s.isEmpty()) {
                        st.execute(s);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to execute SQL resource " + resourcePath, e);
        }
    }

    public synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
