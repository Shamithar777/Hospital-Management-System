package hospital.service.contracts;

import hospital.model.Notification;
import java.util.List;

/**
 * Service contract for internal notifications and observer alerts.
 */
public interface NotificationService {
    void notifyUser(Integer userId, String category, String title, String message);
    void notifyAllAdmins(String category, String title, String message);
    List<Notification> getNotificationsForUser(Integer userId, boolean unreadOnly);
    int getUnreadCount(Integer userId);
    void markAsRead(int notificationId);
    void markAllAsRead(Integer userId);
}
