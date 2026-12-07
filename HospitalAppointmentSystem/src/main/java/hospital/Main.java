package hospital;

import hospital.db.DataSeeder;
import hospital.db.DatabaseManager;
import hospital.service.NotificationServiceImpl;
import hospital.ui.LoginFrame;
import hospital.ui.ThemeManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;

/**
 * HAMS 2.0 Application Entry Point.
 */
public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        ThemeManager.applyInitialTheme();
        log.info("Starting HAMS 3.0...");

        // Initialize database, seed demo data if empty, and migrate legacy appointments.txt
        DatabaseManager.getInstance();
        new DataSeeder().seedIfEmpty();

        // Start background appointment reminder worker
        new NotificationServiceImpl().startReminderWorker();

        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
