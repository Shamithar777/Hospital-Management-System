package hospital.service;

import hospital.dao.NotificationDao;
import hospital.db.DatabaseManager;
import hospital.model.Notification;
import hospital.service.contracts.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Notification service with background ScheduledExecutorService for appointment reminders.
 */
public class NotificationServiceImpl implements NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);
    private final DatabaseManager db;
    private final NotificationDao dao;
    private ScheduledExecutorService scheduler;

    public NotificationServiceImpl() {
        this(DatabaseManager.getInstance());
    }

    public NotificationServiceImpl(DatabaseManager db) {
        this.db = db;
        this.dao = new NotificationDao(db);
    }

    @Override
    public void notifyUser(Integer userId, String category, String title, String message) {
        dao.create(userId, category, title, message);
    }

    @Override
    public void notifyAllAdmins(String category, String title, String message) {
        dao.create(null, category, title, message);
    }

    @Override
    public List<Notification> getNotificationsForUser(Integer userId, boolean unreadOnly) {
        return dao.findForUser(userId, unreadOnly);
    }

    @Override
    public int getUnreadCount(Integer userId) {
        return dao.countUnread(userId);
    }

    @Override
    public void markAsRead(int notificationId) {
        dao.markAsRead(notificationId);
    }

    @Override
    public void markAllAsRead(Integer userId) {
        dao.markAllAsRead(userId);
    }

    public synchronized void startReminderWorker() {
        if (scheduler != null && !scheduler.isShutdown()) return;
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "HAMS-Reminder-Worker");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(this::processTodayReminders, 15, 300, TimeUnit.SECONDS);
    }

    public synchronized void stopReminderWorker() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    private void processTodayReminders() {
        String sql = "SELECT COUNT(*) FROM appointments WHERE appointment_date = ? AND status IN ('BOOKED','CONFIRMED')";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(LocalDate.now()));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    log.debug("Reminder worker checked {} active appointments for today.", rs.getInt(1));
                }
            }
        } catch (Exception e) {
            log.warn("Reminder worker error: {}", e.getMessage());
        }
    }
}
