import { useEffect, useState } from 'react';
import { CheckCircle2, CreditCard, Download, FileText, Pencil, Play, Printer } from 'lucide-react';
import type { PayslipView, Role } from '@/types/eis';
import { api, apiDownload } from '@/lib/api';
import { exportRowsToCsv, formatMoney } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input, Select } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

interface PayrollRunSummary {
  id: number;
  payYear: number;
  payMonth: number;
  status: string;
  generatedBy: string;
  finalizedBy: string | null;
}

export function PayrollPage({ role }: { role: Role }) {
  const isHr = role === 'ADMIN' || role === 'HR';
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [runs, setRuns] = useState<PayrollRunSummary[]>([]);
  const [entries, setEntries] = useState<PayslipView[]>([]);
  const [editEntry, setEditEntry] = useState<PayslipView | null>(null);
  const [editForm, setEditForm] = useState({ allowances: '0', bonuses: '0', otherDeductions: '0', notes: '' });
  const [payslip, setPayslip] = useState<PayslipView | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load(y = year, m = month) {
    setErr(null);
    try {
      const [r, e] = await Promise.all([
        api<PayrollRunSummary[]>('/api/payroll/runs'),
        api<PayslipView[]>(`/api/payroll/entries?year=${y}&month=${m}`),
      ]);
      setRuns(r);
      setEntries(e);
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Failed to load payroll');
    }
  }

  useEffect(() => {
    void load(year, month);
  }, [year, month]);

  async function generateRun() {
    setErr(null);
    try {
      await api('/api/payroll/runs/generate', { method: 'POST', body: JSON.stringify({ year, month }) });
      setMsg(`Generated draft payroll for ${year}-${String(month).padStart(2, '0')}.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Generation failed');
    }
  }

  async function finalizeRun() {
    if (!window.confirm(`Finalize payroll for ${year}-${String(month).padStart(2, '0')}? This locks entries and notifies staff.`)) return;
    try {
      await api('/api/payroll/runs/finalize', { method: 'POST', body: JSON.stringify({ year, month }) });
      setMsg(`Payroll ${year}-${String(month).padStart(2, '0')} finalized.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Finalization failed');
    }
  }

  async function saveDraftEntry(ev: React.FormEvent) {
    ev.preventDefault();
    if (!editEntry) return;
    try {
      await api(`/api/payroll/entries/${editEntry.entryId}`, {
        method: 'PUT',
        body: JSON.stringify({
          allowances: Number(editForm.allowances),
          bonuses: Number(editForm.bonuses),
          otherDeductions: Number(editForm.otherDeductions),
          notes: editForm.notes,
        }),
      });
      setMsg('Draft payslip recalculated.');
      setEditEntry(null);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Recalculation failed');
    }
  }

  const currentRun = runs.find((r) => r.payYear === year && r.payMonth === month);
  const currency = entries[0]?.currencySymbol ?? 'ETB';
  const totalGross = entries.reduce((sum, e) => sum + Number(e.grossPay || 0), 0);
  const totalDeductions = entries.reduce(
    (sum, e) => sum + Number(e.taxDeduction || 0) + Number(e.employeePension || 0) + Number(e.otherDeductions || 0),
    0,
  );
  const totalNet = entries.reduce((sum, e) => sum + Number(e.netPay || 0), 0);

  const columns: Column<PayslipView>[] = [
    { key: 'emp', header: 'Employee', accessor: (r) => `${r.employeeCode} ${r.employeeName}`, render: (r) => <div><p className="font-bold text-slate-900">{r.employeeName}</p><p className="text-xs text-slate-500">{r.employeeCode} &bull; {r.department || 'Unassigned'}</p></div> },
    { key: 'period', header: 'Period', accessor: (r) => `${r.year}-${String(r.month).padStart(2, '0')}`, render: (r) => <span className="font-mono text-xs font-semibold">{r.year}-{String(r.month).padStart(2, '0')}</span> },
    { key: 'base', header: 'Base', accessor: (r) => r.baseSalary, align: 'right', render: (r) => formatMoney(r.baseSalary, r.currencySymbol) },
    { key: 'gross', header: 'Gross Pay', accessor: (r) => r.grossPay, align: 'right', render: (r) => formatMoney(r.grossPay, r.currencySymbol) },
    { key: 'tax', header: 'Income Tax', accessor: (r) => r.taxDeduction, align: 'right', render: (r) => formatMoney(r.taxDeduction, r.currencySymbol) },
    { key: 'pension', header: 'Pension (7%)', accessor: (r) => r.employeePension, align: 'right', render: (r) => formatMoney(r.employeePension, r.currencySymbol) },
    { key: 'net', header: 'Net Pay', accessor: (r) => r.netPay, align: 'right', render: (r) => <span className="font-extrabold text-emerald-700">{formatMoney(r.netPay, r.currencySymbol)}</span> },
    { key: 'status', header: 'Run', accessor: (r) => r.runStatus, render: (r) => <Badge status={r.runStatus} /> },
    {
      key: 'actions', header: 'Payslip', accessor: () => '',
      render: (r) => (
        <div className="flex gap-1.5">
          <Button size="sm" variant="secondary" onClick={() => setPayslip(r)} title="View Payslip"><FileText className="h-3.5 w-3.5" /></Button>
          <Button
            size="sm"
            variant="secondary"
            onClick={() => void apiDownload(`/api/payroll/payslips/${r.entryId}/pdf`, `payslip-${r.employeeCode}-${r.year}-${r.month}.pdf`)}
            title="Download Official PDF Payslip"
          >
            <Download className="h-3.5 w-3.5 text-indigo-600" />
          </Button>
          {isHr && r.runStatus === 'DRAFT' && (
            <Button size="sm" variant="secondary" onClick={() => {
              setEditForm({ allowances: String(r.allowances), bonuses: String(r.bonuses), otherDeductions: String(r.otherDeductions), notes: r.notes || '' });
              setEditEntry(r);
            }} title="Edit Draft Adjustments">
              <Pencil className="h-3.5 w-3.5" />
            </Button>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Compensation & Tax"
        title="Payroll Runs & Payslips"
        description="Automated Ethiopian progressive income tax brackets, overtime multiplier, unpaid leave deductions, and printable payslips."
        icon={CreditCard}
        actions={
          isHr && (
            <>
              <Button size="sm" variant="secondary" onClick={() => void generateRun()}>
                <Play className="h-4 w-4" />Generate Draft Run
              </Button>
              <Button size="sm" variant="success" disabled={!currentRun || currentRun.status === 'FINALIZED'} onClick={() => void finalizeRun()}>
                <CheckCircle2 className="h-4 w-4" />Finalize Run
              </Button>
              {entries.length > 0 && (
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={() =>
                    exportRowsToCsv(
                      `eis-bank-payout-${year}-${month}.csv`,
                      ['Employee Code', 'Employee Name', 'Bank Account', 'TIN', 'Net Pay', 'Income Tax', 'Employee Pension', 'Employer Pension'],
                      entries.map((e) => [e.employeeCode, e.employeeName, e.bankAccount, e.tinNumber, e.netPay, e.taxDeduction, e.employeePension, e.employerPension]),
                    )
                  }
                >
                  <Download className="h-4 w-4" />Bank &amp; Tax Export
                </Button>
              )}
            </>
          )
        }
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      <div className="grid gap-4 sm:grid-cols-3">
        <Card className="p-4 border-l-4 border-l-blue-600">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Total Gross Pay</p>
          <p className="mt-1 text-2xl font-extrabold text-slate-900 tabular-nums">{formatMoney(totalGross, currency)}</p>
        </Card>
        <Card className="p-4 border-l-4 border-l-amber-500">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Tax &amp; Deductions</p>
          <p className="mt-1 text-2xl font-extrabold text-amber-700 tabular-nums">{formatMoney(totalDeductions, currency)}</p>
        </Card>
        <Card className="p-4 border-l-4 border-l-emerald-500">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Total Net Disbursement</p>
          <p className="mt-1 text-2xl font-extrabold text-emerald-700 tabular-nums">{formatMoney(totalNet, currency)}</p>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <div>
            <h4 className="font-bold text-slate-900">Select Pay Period</h4>
            <p className="text-xs text-slate-500">Switch year and month to inspect draft or finalized payslips</p>
          </div>
          {currentRun && <Badge status={currentRun.status} />}
        </CardHeader>
        <CardContent className="flex flex-wrap items-end gap-3">
          <Field label="Year" className="w-28"><Input type="number" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} /></Field>
          <Field label="Month" className="w-40">
            <Select value={month} onChange={(e) => setMonth(Number(e.target.value))}>
              {Array.from({ length: 12 }, (_, i) => i + 1).map((m) => (
                <option key={m} value={m}>{new Date(2026, m - 1, 1).toLocaleString('en-US', { month: 'long' })}</option>
              ))}
            </Select>
          </Field>
        </CardContent>
      </Card>

      <DataTable rows={entries} columns={columns} rowKey={(r) => r.entryId} exportFilename={`eis-payroll-${year}-${month}.csv`} />

      <Modal open={editEntry !== null} onClose={() => setEditEntry(null)} title={`Adjust Draft Payslip — ${editEntry?.employeeName ?? ''}`} maxWidth="max-w-md">
        <form onSubmit={saveDraftEntry} className="space-y-4">
          <Field label="Allowances"><Input type="number" step="0.01" required value={editForm.allowances} onChange={(e) => setEditForm({ ...editForm, allowances: e.target.value })} /></Field>
          <Field label="Bonuses"><Input type="number" step="0.01" required value={editForm.bonuses} onChange={(e) => setEditForm({ ...editForm, bonuses: e.target.value })} /></Field>
          <Field label="Other Deductions"><Input type="number" step="0.01" required value={editForm.otherDeductions} onChange={(e) => setEditForm({ ...editForm, otherDeductions: e.target.value })} /></Field>
          <Field label="Notes"><Input value={editForm.notes} onChange={(e) => setEditForm({ ...editForm, notes: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setEditEntry(null)}>Cancel</Button>
            <Button type="submit">Recalculate Entry</Button>
          </div>
        </form>
      </Modal>

      <Modal open={payslip !== null} onClose={() => setPayslip(null)} title={payslip ? `${payslip.organizationName} — Official Payslip` : ''}>
        {payslip && (
          <div className="space-y-5 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl bg-gradient-to-r from-slate-900 to-blue-950 p-5 text-white">
              <div>
                <p className="text-lg font-extrabold">{payslip.employeeName} ({payslip.employeeCode})</p>
                <p className="text-xs text-slate-300">{payslip.jobTitle || 'Staff'} &bull; {payslip.department || 'Unassigned'}</p>
                {(payslip.bankAccount || payslip.tinNumber) && (
                  <p className="mt-1 text-[11px] text-blue-200">
                    Bank: {payslip.bankAccount || '—'} &bull; TIN: {payslip.tinNumber || '—'}
                  </p>
                )}
              </div>
              <div className="text-right space-y-1">
                <p className="font-mono text-xs font-bold text-blue-200">Period {payslip.year}-{String(payslip.month).padStart(2, '0')}</p>
                <Badge status={payslip.runStatus} />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="rounded-2xl border border-slate-200 bg-slate-50/60 p-4 space-y-2.5">
                <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Earnings</p>
                <div className="flex justify-between"><span>Base Salary</span><span className="font-semibold tabular-nums">{formatMoney(payslip.baseSalary, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between"><span>Allowances</span><span className="font-semibold tabular-nums">{formatMoney(payslip.allowances, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between"><span>Bonuses</span><span className="font-semibold tabular-nums">{formatMoney(payslip.bonuses, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between"><span>Overtime ({payslip.overtimeHours}h)</span><span className="font-semibold tabular-nums">{formatMoney(payslip.overtimePay, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between text-rose-600"><span>Unpaid Leave ({payslip.unpaidLeaveDays}d)</span><span className="font-semibold tabular-nums">-{formatMoney(payslip.unpaidLeaveDeduction, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between border-t border-slate-200 pt-2.5 font-extrabold text-slate-900"><span>Gross Pay</span><span className="tabular-nums">{formatMoney(payslip.grossPay, payslip.currencySymbol)}</span></div>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-slate-50/60 p-4 space-y-2.5">
                <p className="text-xs font-bold uppercase tracking-wider text-slate-500">Deductions &amp; Contributions</p>
                <div className="flex justify-between"><span>Income Tax</span><span className="font-semibold tabular-nums">{formatMoney(payslip.taxDeduction, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between"><span>Employee Pension</span><span className="font-semibold tabular-nums">{formatMoney(payslip.employeePension, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between"><span>Other Deductions</span><span className="font-semibold tabular-nums">{formatMoney(payslip.otherDeductions, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between text-slate-500"><span>Employer Pension (Info)</span><span className="tabular-nums">{formatMoney(payslip.employerPension, payslip.currencySymbol)}</span></div>
                <div className="flex justify-between rounded-xl bg-emerald-50 px-3 py-2.5 text-base font-extrabold text-emerald-800 border border-emerald-200">
                  <span>Net Take-Home Pay</span>
                  <span className="tabular-nums">{formatMoney(payslip.netPay, payslip.currencySymbol)}</span>
                </div>
              </div>
            </div>

            {payslip.notes && <p className="text-xs text-slate-500">Notes: {payslip.notes}</p>}

            <div className="no-print flex justify-end gap-2">
              <Button
                variant="secondary"
                onClick={() => void apiDownload(`/api/payroll/payslips/${payslip.entryId}/pdf`, `payslip-${payslip.employeeCode}-${payslip.year}-${payslip.month}.pdf`)}
              >
                <Download className="h-4 w-4" />Download PDF
              </Button>
              <Button variant="secondary" onClick={() => window.print()}><Printer className="h-4 w-4" />Print Payslip</Button>
              <Button onClick={() => setPayslip(null)}>Close</Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
