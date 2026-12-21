package com.eims.ui;

import com.eims.model.CoreModels.TableData;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;

/**
 * Visual employee profile workspace showing hero banner, personal/employment cards, and leave balances.
 */
public final class ProfilePanel extends JPanel {
    private final JLabel initialsBadge = new JLabel("--", SwingConstants.CENTER);
    private final JLabel fullNameLabel = new JLabel("Employee Profile");
    private final JLabel roleDeptLabel = new JLabel("");
    private final JLabel statusPill = new JLabel("ACTIVE");
    private final JPanel personalGrid = new JPanel(new GridLayout(0, 2, 12, 8));
    private final JPanel employmentGrid = new JPanel(new GridLayout(0, 2, 12, 8));
    private final JTable balanceTable = new JTable();

    public ProfilePanel() {
        setLayout(new BorderLayout(16, 16));
        setBackground(UiTheme.BG_SURFACE);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        add(buildBanner(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(16, 16));
        center.setOpaque(false);

        JPanel cardsRow = new JPanel(new GridLayout(1, 2, 16, 16));
        cardsRow.setOpaque(false);
        cardsRow.add(buildInfoCard("Personal & Contact Information", personalGrid));
        cardsRow.add(buildInfoCard("Employment & Reporting", employmentGrid));
        center.add(cardsRow, BorderLayout.NORTH);

        JPanel balanceCard = new JPanel(new BorderLayout(8, 8));
        JLabel balTitle = new JLabel("My Current Year Leave Balances");
        balTitle.setFont(UiTheme.FONT_SUBTITLE);
        balTitle.setForeground(UiTheme.TEXT_PRIMARY);
        balanceCard.add(balTitle, BorderLayout.NORTH);
        UiTheme.styleTable(balanceTable);
        balanceTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        JScrollPane scroll = new JScrollPane(balanceTable);
        scroll.setBorder(BorderFactory.createLineBorder(UiTheme.BORDER_COLOR, 1));
        balanceCard.add(scroll, BorderLayout.CENTER);
        center.add(UiTheme.card(balanceCard), BorderLayout.CENTER);

        add(center, BorderLayout.CENTER);
    }

    private JPanel buildBanner() {
        JPanel banner = new JPanel(new BorderLayout(16, 8)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setPaint(new GradientPaint(
                        0, 0, new Color(15, 23, 42),
                        getWidth(), getHeight(), new Color(37, 99, 235)));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
            }
        };
        banner.setOpaque(false);
        banner.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        initialsBadge.setOpaque(true);
        initialsBadge.setBackground(new Color(59, 130, 246));
        initialsBadge.setForeground(Color.WHITE);
        initialsBadge.setFont(new Font("SansSerif", Font.BOLD, 22));
        initialsBadge.setPreferredSize(new Dimension(64, 64));
        initialsBadge.setBorder(BorderFactory.createLineBorder(new Color(191, 219, 254), 2, true));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        fullNameLabel.setForeground(Color.WHITE);
        fullNameLabel.setFont(new Font("SansSerif", Font.BOLD, 22));
        roleDeptLabel.setForeground(new Color(219, 234, 254));
        roleDeptLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        text.add(fullNameLabel);
        text.add(Box.createVerticalStrut(4));
        text.add(roleDeptLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        right.setOpaque(false);
        statusPill.setOpaque(true);
        statusPill.setBackground(new Color(220, 252, 231));
        statusPill.setForeground(new Color(21, 128, 61));
        statusPill.setFont(UiTheme.FONT_BOLD);
        statusPill.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        right.add(statusPill);

        banner.add(initialsBadge, BorderLayout.WEST);
        banner.add(text, BorderLayout.CENTER);
        banner.add(right, BorderLayout.EAST);
        return banner;
    }

    private JPanel buildInfoCard(String title, JPanel grid) {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(UiTheme.FONT_SUBTITLE);
        titleLbl.setForeground(UiTheme.TEXT_PRIMARY);
        grid.setOpaque(false);
        card.add(titleLbl, BorderLayout.NORTH);
        card.add(grid, BorderLayout.CENTER);
        UiTheme.card(card);
        return card;
    }

    public void updateProfile(TableData profileData, TableData balancesData) {
        if (profileData != null && !profileData.rows().isEmpty()) {
            Object[] r = profileData.rows().get(0);
            String code = str(r[1]);
            String first = str(r[2]);
            String last = str(r[3]);
            String initials = (first.isEmpty() ? "" : first.substring(0, 1).toUpperCase())
                    + (last.isEmpty() ? "" : last.substring(0, 1).toUpperCase());
            String photoPath = r.length > 21 ? str(r[21]) : "";
            initialsBadge.setIcon(null);
            if (!photoPath.isEmpty() && Files.isRegularFile(Path.of(photoPath))) {
                ImageIcon raw = new ImageIcon(photoPath);
                if (raw.getIconWidth() > 0) {
                    Image scaled = raw.getImage().getScaledInstance(64, 64, Image.SCALE_SMOOTH);
                    initialsBadge.setIcon(new ImageIcon(scaled));
                    initialsBadge.setText("");
                } else {
                    initialsBadge.setText(initials.isEmpty() ? "EM" : initials);
                }
            } else {
                initialsBadge.setText(initials.isEmpty() ? "EM" : initials);
            }
            fullNameLabel.setText(first + " " + last + "  (" + code + ")");

            String job = str(r[11]);
            String dept = str(r[12]);
            roleDeptLabel.setText((job.isEmpty() ? "Employee" : job)
                    + (dept.isEmpty() ? "" : " · " + dept));

            String status = str(r[15]).isEmpty() ? "ACTIVE" : str(r[15]);
            statusPill.setText(status);
            if ("ACTIVE".equalsIgnoreCase(status)) {
                statusPill.setBackground(new Color(220, 252, 231));
                statusPill.setForeground(new Color(21, 128, 61));
            } else {
                statusPill.setBackground(new Color(254, 243, 199));
                statusPill.setForeground(new Color(180, 83, 9));
            }

            personalGrid.removeAll();
            addField(personalGrid, "Work Email", str(r[16]));
            addField(personalGrid, "Phone", str(r[6]));
            addField(personalGrid, "City", str(r[4]));
            addField(personalGrid, "Address", str(r[5]));
            addField(personalGrid, "Date of Birth", str(r[7]));
            addField(personalGrid, "Age / Sex", str(r[8]) + " / " + str(r[9]));
            addField(personalGrid, "Emergency Contact", str(r[19]));
            addField(personalGrid, "Emergency Phone", str(r[20]));
            personalGrid.revalidate();
            personalGrid.repaint();

            employmentGrid.removeAll();
            addField(employmentGrid, "Employee Code", code);
            addField(employmentGrid, "Department", dept);
            addField(employmentGrid, "Job Title", job);
            addField(employmentGrid, "Contract Type", str(r[10]));
            addField(employmentGrid, "Hire Date", str(r[13]));
            addField(employmentGrid, "Probation End", str(r[14]));
            addField(employmentGrid, "Reporting Manager", str(r[18]));
            addField(employmentGrid, "Manager ID", str(r[17]));
            employmentGrid.revalidate();
            employmentGrid.repaint();
        }
        if (balancesData != null) {
            UiTheme.populateTable(balanceTable, balancesData);
            balanceTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        }
    }

    private static void addField(JPanel grid, String label, String value) {
        JLabel k = new JLabel(label);
        k.setForeground(UiTheme.TEXT_MUTED);
        k.setFont(UiTheme.FONT_SMALL);
        JLabel v = new JLabel(value.isEmpty() ? "—" : value);
        v.setForeground(UiTheme.TEXT_PRIMARY);
        v.setFont(UiTheme.FONT_BOLD);
        grid.add(k);
        grid.add(v);
    }

    private static String str(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}
