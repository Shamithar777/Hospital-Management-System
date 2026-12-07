package hospital.ui.components;

import hospital.model.Notification;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Reusable notification feed component with unread indicator dots, clear timestamps,
 * responsive wrapped messages, and Mark All Read action.
 */
public class NotificationPanel extends ModernCard {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");
    private final JPanel listContainer = new JPanel();
    private final JLabel headerLabel;

    public NotificationPanel(String title, Runnable onMarkAllRead) {
        super(new BorderLayout(0, 8), DesignTokens.RADIUS_CARD);

        JPanel hdr = new JPanel(new BorderLayout(8, 0));
        hdr.setOpaque(false);
        headerLabel = new JLabel(title, AppIcons.of(AppIcons.Type.BELL, 16, DesignTokens.primary()), SwingConstants.LEFT);
        headerLabel.setFont(DesignTokens.FONT_H3);
        headerLabel.setForeground(DesignTokens.textMain());
        hdr.add(headerLabel, BorderLayout.WEST);

        if (onMarkAllRead != null) {
            ModernButton markAll = new ModernButton("Mark All Read", ModernButton.Variant.GHOST);
            markAll.setMargin(new Insets(3, 10, 3, 10));
            markAll.addActionListener(e -> onMarkAllRead.run());
            hdr.add(markAll, BorderLayout.EAST);
        }

        listContainer.setLayout(new BoxLayout(listContainer, BoxLayout.Y_AXIS));
        listContainer.setOpaque(false);

        JScrollPane scroll = new JScrollPane(listContainer);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        add(hdr, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    public void setNotifications(List<Notification> items) {
        listContainer.removeAll();
        if (items == null || items.isEmpty()) {
            listContainer.add(new EmptyStatePanel("All caught up", "No notifications right now."));
        } else {
            for (Notification n : items) {
                listContainer.add(buildItem(n));
                listContainer.add(Box.createVerticalStrut(6));
            }
        }
        listContainer.revalidate();
        listContainer.repaint();
    }

    private JPanel buildItem(Notification n) {
        boolean unread = !n.isRead();
        JPanel row = new JPanel(new BorderLayout(8, 4));
        row.setOpaque(true);
        row.setBackground(unread ? DesignTokens.softTint(DesignTokens.primary(), 24) : DesignTokens.bgCard());
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, unread ? 3 : 1, 1, 1,
                        unread ? DesignTokens.primary() : DesignTokens.border()),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titleRow = new JPanel(new BorderLayout(8, 0));
        titleRow.setOpaque(false);

        JPanel leftTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftTitle.setOpaque(false);
        if (unread) {
            JPanel dot = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(DesignTokens.primary());
                    g2.fillOval(0, 0, 8, 8);
                    g2.dispose();
                }
            };
            dot.setOpaque(false);
            dot.setPreferredSize(new Dimension(8, 8));
            leftTitle.add(dot);
        }

        JLabel title = new JLabel(n.getTitle());
        title.setFont(unread ? DesignTokens.FONT_BODY_BOLD : DesignTokens.FONT_BODY);
        title.setForeground(DesignTokens.textMain());
        leftTitle.add(title);

        String ts = n.getCreatedAt() != null ? n.getCreatedAt().format(TIME_FMT) : "Just now";
        JLabel meta = new JLabel(n.getCategory() + " • " + ts);
        meta.setFont(DesignTokens.FONT_CAPTION);
        meta.setForeground(unread ? DesignTokens.secondary() : DesignTokens.textSecondary());

        titleRow.add(leftTitle, BorderLayout.WEST);
        titleRow.add(meta, BorderLayout.EAST);

        JTextArea msg = new JTextArea(n.getMessage());
        msg.setEditable(false);
        msg.setLineWrap(true);
        msg.setWrapStyleWord(true);
        msg.setOpaque(false);
        msg.setBorder(null);
        msg.setFont(DesignTokens.FONT_CAPTION);
        msg.setForeground(DesignTokens.textSecondary());

        row.add(titleRow, BorderLayout.NORTH);
        row.add(msg, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        return row;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (headerLabel != null) headerLabel.setForeground(DesignTokens.textMain());
    }
}
