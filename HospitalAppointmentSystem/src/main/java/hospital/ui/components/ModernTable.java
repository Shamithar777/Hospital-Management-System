package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

/**
 * Enterprise table wrapper with alternating row colors, StatusBadge pill rendering,
 * column sorting, optional pagination, right-click context menu, and empty/loading states.
 */
public class ModernTable extends ModernCard {
    private final JTable table;
    private final DefaultTableModel model;
    private final CardLayout stateLayout = new CardLayout();
    private final JPanel stateContainer = new JPanel(stateLayout);
    private final LoadingPanel loadingPanel = new LoadingPanel("Loading records...");
    private final EmptyStatePanel emptyPanel;
    private final JLabel countLabel = new JLabel("0 records");
    private final JLabel pageLabel = new JLabel("Page 1 of 1");
    private final JButton prevBtn = new ModernButton("Prev", ModernButton.Variant.GHOST);
    private final JButton nextBtn = new ModernButton("Next", ModernButton.Variant.GHOST);
    private final JPanel footer = new JPanel(new BorderLayout(8, 0));

    private final List<Object[]> allRows = new ArrayList<>();
    private final Set<Integer> badgeColumns = new HashSet<>();
    private int pageSize = 25;
    private int currentPage = 1;
    private JPopupMenu contextMenu;

    public ModernTable(String[] columns) {
        this(columns, 25, "No matching records", "Add a new record or clear filters to see results.");
    }

    public ModernTable(String[] columns, int pageSize, String emptyTitle, String emptySubtitle) {
        super(new BorderLayout(0, 8), DesignTokens.RADIUS_CARD);
        this.pageSize = pageSize;
        this.emptyPanel = new EmptyStatePanel(emptyTitle, emptySubtitle);

        this.model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        this.table = new JTable(model);
        table.setRowHeight(36);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(10, 0));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowSorter(new TableRowSorter<>(model));
        table.setFont(DesignTokens.FONT_BODY);
        table.getTableHeader().setFont(DesignTokens.FONT_CAPTION_BOLD);
        table.getTableHeader().setReorderingAllowed(false);

        detectBadgeColumns(columns);
        installRenderers();

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        scroll.getHorizontalScrollBar().setUnitIncrement(14);

        stateContainer.setOpaque(false);
        stateContainer.add(scroll, "TABLE");
        stateContainer.add(emptyPanel, "EMPTY");
        stateContainer.add(loadingPanel, "LOADING");

        // Pagination Footer
        footer.setOpaque(false);
        countLabel.setFont(DesignTokens.FONT_CAPTION);
        countLabel.setForeground(DesignTokens.textSecondary());

        JPanel pager = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pager.setOpaque(false);
        pageLabel.setFont(DesignTokens.FONT_CAPTION_BOLD);
        pageLabel.setForeground(DesignTokens.textSecondary());
        prevBtn.addActionListener(e -> {
            if (currentPage > 1) {
                currentPage--;
                renderPage();
            }
        });
        nextBtn.addActionListener(e -> {
            if (currentPage < totalPages()) {
                currentPage++;
                renderPage();
            }
        });
        pager.add(prevBtn);
        pager.add(pageLabel);
        pager.add(nextBtn);

        footer.add(countLabel, BorderLayout.WEST);
        footer.add(pager, BorderLayout.EAST);

        add(stateContainer, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { maybeShowPopup(e); }
            @Override
            public void mouseReleased(MouseEvent e) { maybeShowPopup(e); }
        });
    }

    private void detectBadgeColumns(String[] columns) {
        for (int i = 0; i < columns.length; i++) {
            String c = columns[i].toLowerCase(Locale.ENGLISH);
            if (c.contains("status") || c.contains("priority") || c.equals("active") || c.equals("read") || c.equals("demo data")) {
                badgeColumns.add(i);
            }
        }
    }

    private void installRenderers() {
        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                if (badgeColumns.contains(col) && value != null) {
                    String txt = String.valueOf(value);
                    if ("true".equalsIgnoreCase(txt)) txt = "ACTIVE";
                    else if ("false".equalsIgnoreCase(txt)) txt = "INACTIVE";
                    StatusBadge badge = new StatusBadge(txt);
                    JPanel wrap = new JPanel(new GridBagLayout());
                    wrap.setOpaque(true);
                    wrap.setBackground(isSelected ? DesignTokens.selectionBg()
                            : (row % 2 == 0 ? DesignTokens.bgCard() : DesignTokens.rowAlt()));
                    wrap.add(badge);
                    return wrap;
                }
                Component c = super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, col);
                c.setFont(DesignTokens.FONT_BODY);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? DesignTokens.bgCard() : DesignTokens.rowAlt());
                    c.setForeground(DesignTokens.textMain());
                } else {
                    c.setBackground(DesignTokens.selectionBg());
                    c.setForeground(DesignTokens.textMain());
                }
                if (c instanceof JLabel) {
                    ((JLabel) c).setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                }
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);
    }

    private void maybeShowPopup(MouseEvent e) {
        if (contextMenu != null && e.isPopupTrigger()) {
            int row = table.rowAtPoint(e.getPoint());
            if (row >= 0) {
                table.setRowSelectionInterval(row, row);
            }
            contextMenu.show(e.getComponent(), e.getX(), e.getY());
        }
    }

    public void setContextMenu(JPopupMenu menu) {
        this.contextMenu = menu;
    }

    public void setFooterVisible(boolean visible) {
        footer.setVisible(visible);
    }

    public void setColumnWidths(int... widths) {
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        TableColumnModel cm = table.getColumnModel();
        for (int i = 0; i < widths.length && i < cm.getColumnCount(); i++) {
            TableColumn col = cm.getColumn(i);
            col.setPreferredWidth(widths[i]);
            col.setMinWidth(Math.min(widths[i], 55));
        }
    }

    public void setLoading(boolean loading) {
        stateLayout.show(stateContainer, loading ? "LOADING" : (allRows.isEmpty() ? "EMPTY" : "TABLE"));
    }

    public void setRows(List<Object[]> rows) {
        allRows.clear();
        if (rows != null) {
            allRows.addAll(rows);
        }
        currentPage = 1;
        renderPage();
    }

    private int totalPages() {
        if (pageSize <= 0 || allRows.isEmpty()) return 1;
        return (int) Math.ceil((double) allRows.size() / pageSize);
    }

    private void renderPage() {
        model.setRowCount(0);
        if (allRows.isEmpty()) {
            countLabel.setText("0 records");
            pageLabel.setText("Page 1 of 1");
            prevBtn.setEnabled(false);
            nextBtn.setEnabled(false);
            stateLayout.show(stateContainer, "EMPTY");
            return;
        }
        int total = totalPages();
        currentPage = Math.min(currentPage, total);
        int start = pageSize <= 0 ? 0 : (currentPage - 1) * pageSize;
        int end = pageSize <= 0 ? allRows.size() : Math.min(start + pageSize, allRows.size());
        for (int i = start; i < end; i++) {
            model.addRow(allRows.get(i));
        }
        countLabel.setText(String.format("Showing %d-%d of %d records", start + 1, end, allRows.size()));
        pageLabel.setText("Page " + currentPage + " of " + total);
        prevBtn.setEnabled(currentPage > 1);
        nextBtn.setEnabled(currentPage < total);
        stateLayout.show(stateContainer, "TABLE");
    }

    public JTable getTable() {
        return table;
    }

    public DefaultTableModel getModel() {
        return model;
    }

    public int getSelectedModelRow() {
        int viewRow = table.getSelectedRow();
        return viewRow < 0 ? -1 : table.convertRowIndexToModel(viewRow);
    }

    public Object getSelectedValueAt(int modelColumn) {
        int r = getSelectedModelRow();
        return r < 0 ? null : model.getValueAt(r, modelColumn);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (countLabel != null) countLabel.setForeground(DesignTokens.textSecondary());
        if (pageLabel != null) pageLabel.setForeground(DesignTokens.textSecondary());
        if (table != null) {
            table.repaint();
        }
    }
}
