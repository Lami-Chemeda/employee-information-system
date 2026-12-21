package com.eims.service;

import com.eims.model.CoreModels.TableData;
import com.eims.model.HrModels.PayslipDetail;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.JTable;

/**
 * Generates formula-safe CSV exports and printable HTML reports (payslips & directories).
 */
public final class ReportExportService {
    private ReportExportService() {
    }

    public static void exportTableToCsv(JTable table, Path path) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (int col = 0; col < table.getColumnCount(); col++) {
                if (col > 0) {
                    writer.write(',');
                }
                writer.write(ValidationUtils.sanitizeCsvCell(table.getColumnName(col)));
            }
            writer.newLine();
            for (int row = 0; row < table.getRowCount(); row++) {
                for (int col = 0; col < table.getColumnCount(); col++) {
                    if (col > 0) {
                        writer.write(',');
                    }
                    writer.write(ValidationUtils.sanitizeCsvCell(table.getValueAt(row, col)));
                }
                writer.newLine();
            }
        }
    }

    public static void exportTableDataToCsv(TableData data, Path path) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (int col = 0; col < data.columns().length; col++) {
                if (col > 0) {
                    writer.write(',');
                }
                writer.write(ValidationUtils.sanitizeCsvCell(data.columns()[col]));
            }
            writer.newLine();
            for (Object[] row : data.rows()) {
                for (int col = 0; col < data.columns().length; col++) {
                    if (col > 0) {
                        writer.write(',');
                    }
                    writer.write(ValidationUtils.sanitizeCsvCell(row[col]));
                }
                writer.newLine();
            }
        }
    }

    public static String renderPayslipHtml(PayslipDetail p) {
        String cur = escapeHtml(p.currencySymbol() == null || p.currencySymbol().isBlank() ? "ETB" : p.currencySymbol());
        return """
                <html>
                <body style="font-family: SansSerif; margin: 18px; color: #1e293b;">
                  <div style="border: 1px solid #cbd5e1; padding: 18px;">
                    <h2 style="margin: 0 0 4px 0; color: #0f172a;">%s — Payslip</h2>
                    <p style="margin: 0 0 14px 0; color: #475569;">Period: <b>%d-%02d</b> &nbsp;|&nbsp; Status: <b>%s</b> &nbsp;|&nbsp; Run #%d</p>
                    <table style="width: 100%%; border-collapse: collapse; margin-bottom: 14px;">
                      <tr><td><b>Employee:</b> %s (%s)</td><td><b>Department:</b> %s</td></tr>
                      <tr><td><b>Job Title:</b> %s</td><td><b>Employee ID:</b> %d</td></tr>
                    </table>
                    <table style="width: 100%%; border-collapse: collapse;" border="1" cellpadding="6" cellspacing="0">
                      <tr style="background-color: #f1f5f9;">
                        <th align="left">Earnings / Deductions</th>
                        <th align="right">Amount (%s)</th>
                      </tr>
                      <tr><td>Base Monthly Salary</td><td align="right">%s</td></tr>
                      <tr><td>Allowances</td><td align="right">%s</td></tr>
                      <tr><td>Bonuses</td><td align="right">%s</td></tr>
                      <tr><td>Overtime Pay (%s hrs)</td><td align="right">%s</td></tr>
                      <tr><td>Unpaid Leave Deduction (%d days)</td><td align="right">-%s</td></tr>
                      <tr style="background-color: #f8fafc; font-weight: bold;">
                        <td>Gross Taxable Pay</td><td align="right">%s</td>
                      </tr>
                      <tr><td>Income Tax Deduction</td><td align="right">-%s</td></tr>
                      <tr><td>Employee Pension Contribution</td><td align="right">-%s</td></tr>
                      <tr><td>Other Deductions</td><td align="right">-%s</td></tr>
                      <tr style="background-color: #e2e8f0; font-weight: bold;">
                        <td>Net Pay</td><td align="right">%s</td>
                      </tr>
                      <tr><td style="color:#64748b;">Employer Pension Contribution (Info)</td><td align="right" style="color:#64748b;">%s</td></tr>
                    </table>
                    <p style="margin-top: 12px; color: #475569;"><b>Notes:</b> %s</p>
                  </div>
                </body>
                </html>
                """.formatted(
                escapeHtml(p.organizationName()),
                p.year(), p.month(), escapeHtml(p.runStatus()), p.runId(),
                escapeHtml(p.employeeName()), escapeHtml(p.employeeCode()), escapeHtml(p.department()),
                escapeHtml(p.jobTitle()), p.employeeId(), cur,
                p.baseSalary(), p.allowances(), p.bonuses(), p.overtimeHours(), p.overtimePay(),
                p.unpaidLeaveDays(), p.unpaidLeaveDeduction(), p.grossPay(),
                p.taxDeduction(), p.employeePension(), p.otherDeductions(), p.netPay(),
                p.employerPension(),
                p.notes() == null || p.notes().isBlank() ? "None" : escapeHtml(p.notes()));
    }

    public static String renderTableReportHtml(String title, JTable table) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style='font-family:SansSerif;margin:16px;color:#1e293b;'>");
        sb.append("<h2 style='margin:0 0 6px 0;color:#0f172a;'>").append(escapeHtml(title)).append("</h2>");
        sb.append("<p style='margin:0 0 12px 0;color:#475569;'>Rows: ").append(table.getRowCount()).append("</p>");
        sb.append("<table border='1' cellpadding='5' cellspacing='0' style='width:100%;border-collapse:collapse;font-size:11px;'>");
        sb.append("<tr style='background-color:#f1f5f9;'>");
        for (int col = 0; col < table.getColumnCount(); col++) {
            sb.append("<th align='left'>").append(escapeHtml(table.getColumnName(col))).append("</th>");
        }
        sb.append("</tr>");
        for (int row = 0; row < table.getRowCount(); row++) {
            sb.append("<tr>");
            for (int col = 0; col < table.getColumnCount(); col++) {
                Object val = table.getValueAt(row, col);
                sb.append("<td>").append(escapeHtml(val == null ? "" : val.toString())).append("</td>");
            }
            sb.append("</tr>");
        }
        sb.append("</table></body></html>");
        return sb.toString();
    }

    public static String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
