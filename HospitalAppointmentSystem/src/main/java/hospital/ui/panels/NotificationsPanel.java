package hospital.ui.panels;

import hospital.model.Notification;
import hospital.security.SessionManager;
import hospital.service.NotificationServiceImpl;
import hospital.ui.components.ModernButton;
import hospital.ui.components.ModernTable;
import hospital.ui.components.PageHeader;
import hospital.ui.theme.AppIcons;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Notification Center module.
 */
public class NotificationsPanel extends BasePanel {
    private final NotificationServiceImpl service = new NotificationServiceImpl();
    private ModernTable table;

    public NotificationsPanel() {
        PageHeader header = new PageHeader(
                "Notification Center",
                "Track appointment alerts, queue events, and billing notifications");

        ModernButton readBtn = new ModernButton("Mark Selected Read", ModernButton.Variant.SECONDARY);
        ModernButton allBtn = new ModernButton("Mark All Read", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.CHECK, 14, Color.WHITE));
        readBtn.addActionListener(e -> markSelectedRead());
        allBtn.addActionListener(e -> markAllRead());
        header.addAction(readBtn);
        header.addAction(allBtn);
        add(header, BorderLayout.NORTH);

        table = new ModernTable(new String[]{"ID", "Category", "Title", "Message", "Status", "Timestamp"}, 25,
                "No notifications", "You're all caught up!");
        add(table, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(() -> service.getNotificationsForUser(SessionManager.getCurrentUserId(), false), list -> {
            List<Object[]> rows = new ArrayList<>();
            for (Notification n : list) {
                rows.add(new Object[]{
                        n.getNotificationId(), n.getCategory(), n.getTitle(),
                        n.getMessage(), n.isRead() ? "READ" : "UNREAD", n.getCreatedAt()
                });
            }
            table.setRows(rows);
        });
    }

    private void markSelectedRead() {
        Object idObj = table.getSelectedValueAt(0);
        if (!(idObj instanceof Integer)) return;
        int id = (Integer) idObj;
        runAsync(() -> { service.markAsRead(id); return null; }, v -> refreshData());
    }

    private void markAllRead() {
        runAsync(() -> { service.markAllAsRead(SessionManager.getCurrentUserId()); return null; }, v -> refreshData());
    }
}
