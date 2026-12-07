package hospital.ui.panels;

import hospital.dao.AuditLogDao;
import hospital.model.AuditLog;
import hospital.ui.components.ModernButton;
import hospital.ui.components.ModernTable;
import hospital.ui.components.PageHeader;
import hospital.ui.theme.AppIcons;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * HAMS 3.0 Security & Compliance Audit Log module.
 */
public class AuditLogsPanel extends BasePanel {
    private final AuditLogDao auditDao = new AuditLogDao();
    private ModernTable table;

    public AuditLogsPanel() {
        PageHeader header = new PageHeader(
                "Security & System Audit Logs",
                "Immutable record of logins, clinical record accesses, billing, and administrative changes");

        ModernButton refreshBtn = new ModernButton("Refresh Logs", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.REFRESH, 14, Color.WHITE));
        refreshBtn.addActionListener(e -> refreshData());
        header.addAction(refreshBtn);
        add(header, BorderLayout.NORTH);

        table = new ModernTable(new String[]{
                "Audit ID", "Username", "Action", "Entity", "Entity ID", "Description", "Timestamp"
        }, 30, "No audit logs", "System events will be recorded here.");
        add(table, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        table.setLoading(true);
        runAsync(() -> auditDao.findRecent(200), list -> {
            List<Object[]> rows = new ArrayList<>();
            for (AuditLog a : list) {
                rows.add(new Object[]{
                        a.getAuditId(), a.getUsername(), a.getAction(), a.getEntityType(),
                        a.getEntityId(), a.getDescription(), a.getCreatedAt()
                });
            }
            table.setRows(rows);
        });
    }
}
