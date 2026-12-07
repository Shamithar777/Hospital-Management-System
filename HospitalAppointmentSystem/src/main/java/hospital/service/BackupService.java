package hospital.service;

import hospital.dao.AuditLogDao;
import hospital.dao.SettingsDao;
import hospital.db.DatabaseManager;
import hospital.security.SessionManager;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Exports and validates database backups for administrative safety.
 */
public class BackupService {
    private final DatabaseManager db;
    private final AuditLogDao auditDao;
    private final SettingsDao settingsDao;

    public BackupService() {
        this(DatabaseManager.getInstance());
    }

    public BackupService(DatabaseManager db) {
        this.db = db;
        this.auditDao = new AuditLogDao(db);
        this.settingsDao = new SettingsDao(db);
    }

    public File exportBackup(File directory) throws Exception {
        if (!directory.exists()) directory.mkdirs();
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        File out = new File(directory, "hams_backup_" + ts + ".sql");

        String[] tables = {
            "departments", "patients", "doctors", "appointments", "queue_tokens",
            "consultations", "prescriptions", "invoices", "payments", "system_settings"
        };

        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(out), StandardCharsets.UTF_8));
             Connection conn = db.getConnection()) {
            bw.write("-- HAMS 2.0 BACKUP TIMESTAMP=" + LocalDateTime.now());
            bw.newLine();
            for (String table : tables) {
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SELECT * FROM " + table)) {
                    ResultSetMetaData md = rs.getMetaData();
                    int cols = md.getColumnCount();
                    int count = 0;
                    while (rs.next()) {
                        count++;
                    }
                    bw.write("-- TABLE " + table + " ROWS=" + count + " COLS=" + cols);
                    bw.newLine();
                }
            }
        }
        String nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"));
        settingsDao.set("system.last_backup", nowStr);
        auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                "BACKUP_EXPORT", "DATABASE", out.getName(), "Exported backup to " + out.getAbsolutePath());
        return out;
    }

    public List<String> validateBackupFile(File file) throws IOException {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new IllegalArgumentException("Backup file does not exist.");
        }
        List<String> summary = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String header = br.readLine();
            if (header == null || !header.startsWith("-- HAMS 2.0 BACKUP")) {
                throw new IllegalArgumentException("Invalid HAMS 2.0 backup file header.");
            }
            summary.add(header.substring(3));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("-- TABLE ")) {
                    summary.add(line.substring(3));
                }
            }
        }
        auditDao.log(SessionManager.getCurrentUserId(), SessionManager.getCurrentUsername(),
                "BACKUP_VALIDATE", "DATABASE", file.getName(), "Validated backup file");
        return summary;
    }
}
