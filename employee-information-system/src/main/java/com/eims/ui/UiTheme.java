package com.eims.ui;

import com.eims.model.CoreModels.TableData;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Set;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * Shared Swing theme palette, custom-painted high-contrast buttons, typography, and table renderers.
 */
public final class UiTheme {
    public static final Color SIDEBAR_BG = new Color(15, 23, 42);
    public static final Color SIDEBAR_BG_BOTTOM = new Color(30, 41, 59);
    public static final Color SIDEBAR_ACTIVE = new Color(30, 58, 138);
    public static final Color SIDEBAR_HOVER = new Color(30, 41, 59);
    public static final Color SIDEBAR_TEXT = new Color(226, 232, 240);
    public static final Color SIDEBAR_MUTED = new Color(148, 163, 184);

    public static final Color PRIMARY = new Color(37, 99, 235);
    public static final Color PRIMARY_HOVER = new Color(29, 78, 216);
    public static final Color PRIMARY_PRESSED = new Color(30, 64, 175);

    public static final Color SUCCESS = new Color(5, 150, 105);
    public static final Color SUCCESS_HOVER = new Color(4, 120, 87);

    public static final Color DANGER = new Color(220, 38, 38);
    public static final Color DANGER_HOVER = new Color(185, 28, 28);

    public static final Color WARNING = new Color(217, 119, 6);

    public static final Color BG_SURFACE = new Color(241, 245, 249);
    public static final Color CARD_BG = Color.WHITE;
    public static final Color BORDER_COLOR = new Color(203, 213, 225);
    public static final Color TEXT_PRIMARY = new Color(15, 23, 42);
    public static final Color TEXT_SECONDARY = new Color(51, 65, 85);
    public static final Color TEXT_MUTED = new Color(100, 116, 139);
    public static final Color ROW_ALT = new Color(248, 250, 252);
    public static final Color TABLE_HEADER_BG = new Color(226, 232, 240);

    public static final Font FONT_HERO = new Font("SansSerif", Font.BOLD, 26);
    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 21);
    public static final Font FONT_SUBTITLE = new Font("SansSerif", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 12);

    private static final Set<String> GREEN_STATUS = Set.of(
            "ACTIVE", "APPROVED", "VALID", "PRESENT", "FINALIZED", "ACKNOWLEDGED", "TRUE");
    private static final Set<String> AMBER_STATUS = Set.of(
            "PENDING", "PENDING_MANAGER", "PENDING_HR", "ON_LEAVE", "EXPIRING_SOON", "LATE", "HALF_DAY", "DRAFT", "SUBMITTED");
    private static final Set<String> RED_STATUS = Set.of(
            "TERMINATED", "REJECTED", "REJECTED_MANAGER", "REJECTED_HR", "EXPIRED", "FALSE");

    private UiTheme() {
    }

    public static void apply() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {
            // Fall back to default look and feel.
        }
        UIManager.put("control", BG_SURFACE);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("TableHeader.font", FONT_BOLD);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Button.font", FONT_BODY);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
    }

    public static JButton primaryButton(String text) {
        return new ModernButton(text, PRIMARY, PRIMARY_HOVER, PRIMARY_PRESSED, Color.WHITE, null);
    }

    public static JButton successButton(String text) {
        return new ModernButton(text, SUCCESS, SUCCESS_HOVER, new Color(6, 95, 70), Color.WHITE, null);
    }

    public static JButton secondaryButton(String text) {
        return new ModernButton(text, Color.WHITE, new Color(241, 245, 249), new Color(226, 232, 240),
                TEXT_PRIMARY, BORDER_COLOR);
    }

    public static JButton accentOutlineButton(String text) {
        return new ModernButton(text, Color.WHITE, new Color(239, 246, 255), new Color(219, 234, 254),
                PRIMARY_HOVER, PRIMARY);
    }

    public static JButton dangerButton(String text) {
        return new ModernButton(text, DANGER, DANGER_HOVER, new Color(153, 27, 27), Color.WHITE, null);
    }

    public static void styleField(JTextField field) {
        field.setFont(new Font("SansSerif", Font.PLAIN, 14));
        field.setForeground(TEXT_PRIMARY);
        field.setBackground(Color.WHITE);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
    }

    public static JComponent card(JComponent inner) {
        inner.setBackground(CARD_BG);
        inner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));
        return inner;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(34);
        table.setFont(FONT_BODY);
        table.setShowGrid(true);
        table.setGridColor(new Color(226, 232, 240));
        table.setFillsViewportHeight(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(TEXT_PRIMARY);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 38));
        table.getTableHeader().setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                lbl.setBackground(TABLE_HEADER_BG);
                lbl.setForeground(TEXT_PRIMARY);
                lbl.setFont(FONT_BOLD);
                lbl.setOpaque(true);
                lbl.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 2, 1, BORDER_COLOR),
                        BorderFactory.createEmptyBorder(0, 10, 0, 10)));
                lbl.setHorizontalAlignment(SwingConstants.LEFT);
                return lbl;
            }
        });

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component comp = super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                if (comp instanceof JLabel lbl) {
                    lbl.setOpaque(true);
                    lbl.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                    String text = value == null ? "" : value.toString().trim();
                    String upper = text.toUpperCase(java.util.Locale.ROOT);
                    String colName = tbl.getColumnName(column).toUpperCase(java.util.Locale.ROOT);
                    boolean isStatusCol = colName.contains("STATUS") || colName.equals("ACTIVE");
                    boolean isMoneyOrCount = value instanceof Number && !colName.endsWith("ID") && !colName.equals("YEAR");

                    lbl.setHorizontalAlignment(isMoneyOrCount ? SwingConstants.RIGHT : SwingConstants.LEFT);
                    lbl.setFont(FONT_BODY);

                    if (!isSelected) {
                        Color bg = row % 2 == 0 ? Color.WHITE : ROW_ALT;
                        Color fg = TEXT_PRIMARY;
                        if (isStatusCol && !upper.isEmpty()) {
                            lbl.setFont(FONT_BOLD);
                            lbl.setHorizontalAlignment(SwingConstants.CENTER);
                            if (GREEN_STATUS.contains(upper)) {
                                bg = new Color(220, 252, 231);
                                fg = new Color(21, 128, 61);
                            } else if (AMBER_STATUS.contains(upper)) {
                                bg = new Color(254, 243, 199);
                                fg = new Color(180, 83, 9);
                            } else if (RED_STATUS.contains(upper)) {
                                bg = new Color(254, 226, 226);
                                fg = new Color(185, 28, 28);
                            } else {
                                bg = new Color(241, 245, 249);
                                fg = new Color(71, 85, 105);
                            }
                        }
                        lbl.setBackground(bg);
                        lbl.setForeground(fg);
                    }
                }
                return comp;
            }
        });
    }

    public static void populateTable(JTable table, TableData data) {
        DefaultTableModel model = new DefaultTableModel(data.columns(), 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (Object[] row : data.rows()) {
            model.addRow(row);
        }
        table.setModel(model);
        table.setAutoCreateRowSorter(true);
        for (int col = 0; col < table.getColumnCount(); col++) {
            int maxWidth = Math.max(100, table.getColumnName(col).length() * 10 + 32);
            for (int row = 0; row < Math.min(35, table.getRowCount()); row++) {
                Object val = table.getValueAt(row, col);
                if (val != null) {
                    maxWidth = Math.max(maxWidth, Math.min(320, val.toString().length() * 8 + 28));
                }
            }
            table.getColumnModel().getColumn(col).setPreferredWidth(maxWidth);
        }
    }

    public static void applyFilter(JTable table, String query) {
        if (table.getRowSorter() instanceof TableRowSorter<?> sorter) {
            String trimmed = query == null ? "" : query.trim();
            sorter.setRowFilter(trimmed.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(trimmed)));
        }
    }

    public static int selectedIntId(JTable table) {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            throw new IllegalArgumentException("Select a row first.");
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return Integer.parseInt(table.getModel().getValueAt(modelRow, 0).toString());
    }

    public static long selectedLongId(JTable table) {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            throw new IllegalArgumentException("Select a row first.");
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return Long.parseLong(table.getModel().getValueAt(modelRow, 0).toString());
    }

    public static String selectedString(JTable table, int column) {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            throw new IllegalArgumentException("Select a row first.");
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object value = table.getModel().getValueAt(modelRow, column);
        return value == null ? "" : value.toString();
    }

    /**
     * Custom-painted flat rounded button immune to Nimbus gradient washout.
     */
    private static final class ModernButton extends JButton {
        private final Color baseBg;
        private final Color hoverBg;
        private final Color pressedBg;
        private final Color textColor;
        private final Color borderColor;

        ModernButton(String text, Color baseBg, Color hoverBg, Color pressedBg, Color textColor, Color borderColor) {
            super(text);
            this.baseBg = baseBg;
            this.hoverBg = hoverBg;
            this.pressedBg = pressedBg;
            this.textColor = textColor;
            this.borderColor = borderColor;
            setFont(FONT_BOLD);
            setForeground(textColor);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            ButtonModel model = getModel();
            Color fill = baseBg;
            if (!isEnabled()) {
                fill = new Color(203, 213, 225);
            } else if (model.isPressed()) {
                fill = pressedBg;
            } else if (model.isRollover()) {
                fill = hoverBg;
            }
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            }
            g2.dispose();
            setForeground(isEnabled() ? textColor : TEXT_MUTED);
            super.paintComponent(g);
        }
    }
}
