import { useEffect, useState } from 'react';
import { CalendarDays, CalendarPlus, Check, Plus, Trash2, Upload, X } from 'lucide-react';
import type { AuthSession, Holiday, LeaveBalanceView, LeavePolicy } from '@/types/eis';
import { api, apiUpload } from '@/lib/api';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input, Select, Textarea } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

interface LeaveReqRow {
  id: number;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  leaveType: string;
  startDate: string;
  endDate: string;
  daysRequested: number;
  reason: string;
  status: string;
  managerNote: string;
  hrNote: string;
}

export function LeavePage({ session }: { session: AuthSession }) {
  const isHr = session.role === 'ADMIN' || session.role === 'HR';
  const canDecide = isHr || session.role === 'MANAGER';
  const [balances, setBalances] = useState<LeaveBalanceView[]>([]);
  const [requests, setRequests] = useState<LeaveReqRow[]>([]);
  const [policies, setPolicies] = useState<LeavePolicy[]>([]);
  const [holidays, setHolidays] = useState<Holiday[]>([]);

  const [reqModal, setReqModal] = useState(false);
  const [reqForm, setReqForm] = useState({ startDate: '', endDate: '', leaveType: 'ANNUAL', reason: '', attachmentPath: '' });
  const [uploading, setUploading] = useState(false);
  const [holModal, setHolModal] = useState(false);
  const [holForm, setHolForm] = useState({ holidayDate: '', name: '' });
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    setErr(null);
    try {
      const [bal, reqs, pol, hol] = await Promise.all([
        api<LeaveBalanceView[]>('/api/leave/balances'),
        api<LeaveReqRow[]>('/api/leave/requests'),
        api<LeavePolicy[]>('/api/leave/policies'),
        api<Holiday[]>('/api/leave/holidays'),
      ]);
      setBalances(bal);
      setRequests(reqs);
      setPolicies(pol);
      setHolidays(hol);
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Failed to load leave workspace');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function submitLeave(ev: React.FormEvent) {
    ev.preventDefault();
    setErr(null);
    try {
      await api('/api/leave/requests', { method: 'POST', body: JSON.stringify(reqForm) });
      setMsg('Leave request submitted.');
      setReqModal(false);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Submission failed');
    }
  }

  async function decide(id: number, approve: boolean) {
    const note = window.prompt(approve ? 'Optional approval note:' : 'Rejection reason (recommended):', '') ?? '';
    try {
      await api(`/api/leave/requests/${id}/decide`, { method: 'POST', body: JSON.stringify({ approve, note }) });
      setMsg(approve ? 'Leave decision saved.' : 'Leave request rejected.');
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Decision failed');
    }
  }

  async function cancelReq(id: number) {
    try {
      await api(`/api/leave/requests/${id}/cancel`, { method: 'POST' });
      setMsg('Leave request cancelled.');
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Cancel failed');
    }
  }

  async function addHoliday(ev: React.FormEvent) {
    ev.preventDefault();
    try {
      await api('/api/leave/holidays', { method: 'POST', body: JSON.stringify(holForm) });
      setHolModal(false);
      setHolForm({ holidayDate: '', name: '' });
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Holiday save failed');
    }
  }

  async function removeHoliday(date: string) {
    try {
      await api(`/api/leave/holidays/${date}`, { method: 'DELETE' });
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Delete failed');
    }
  }

  const columns: Column<LeaveReqRow>[] = [
    { key: 'emp', header: 'Employee', accessor: (r) => `${r.employeeCode} ${r.employeeName}`, render: (r) => <div><p className="font-bold text-slate-900">{r.employeeName}</p><p className="text-xs text-slate-500">{r.employeeCode}</p></div> },
    { key: 'type', header: 'Type', accessor: (r) => r.leaveType, render: (r) => <Badge tone="purple">{r.leaveType}</Badge> },
    { key: 'dates', header: 'Dates', accessor: (r) => `${r.startDate} to ${r.endDate}`, render: (r) => <span>{r.startDate} &rarr; {r.endDate} <strong className="text-slate-900">({r.daysRequested}d)</strong></span> },
    { key: 'reason', header: 'Reason', accessor: (r) => r.reason },
    { key: 'status', header: 'Stage / Status', accessor: (r) => r.status, render: (r) => <Badge status={r.status} /> },
    {
      key: 'actions', header: 'Actions', accessor: () => '',
      render: (r) => (
        <div className="flex gap-1.5">
          {canDecide && (r.status === 'PENDING' || (isHr && r.status === 'MANAGER_APPROVED')) && r.employeeId !== session.employeeId && (
            <>
              <Button size="sm" variant="success" onClick={() => void decide(r.id, true)} title="Approve"><Check className="h-3.5 w-3.5" /></Button>
              <Button size="sm" variant="danger" onClick={() => void decide(r.id, false)} title="Reject"><X className="h-3.5 w-3.5" /></Button>
            </>
          )}
          {r.employeeId === session.employeeId && (r.status === 'PENDING' || r.status === 'MANAGER_APPROVED') && (
            <Button size="sm" variant="secondary" onClick={() => void cancelReq(r.id)}>Cancel</Button>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Time Off & Policies"
        title="Leave Management & Holidays"
        description="Track personal leave entitlements, submit requests, and execute two-stage Manager-to-HR approvals."
        icon={CalendarDays}
        actions={
          session.employeeId && (
            <Button size="sm" onClick={() => setReqModal(true)}>
              <CalendarPlus className="h-4 w-4" />Request Leave
            </Button>
          )
        }
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      {balances.length > 0 && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {balances.slice(0, 4).map((b) => {
            const pct = b.annualQuota > 0 ? Math.min(100, Math.round(((b.usedDays + b.pendingDays) / b.annualQuota) * 100)) : 0;
            return (
              <Card key={b.code} className="p-5 space-y-2.5 hover:-translate-y-0.5">
                <p className="text-[11px] font-bold uppercase tracking-wider text-indigo-600">{b.displayName}</p>
                <p className="text-2xl font-extrabold text-slate-900 tabular-nums">
                  {b.remainingDays} <span className="text-sm font-medium text-slate-500">days left</span>
                </p>
                <div className="h-2 overflow-hidden rounded-full bg-slate-100">
                  <div className="h-full rounded-full bg-gradient-to-r from-blue-600 to-indigo-600" style={{ width: `${pct}%` }} />
                </div>
                <p className="text-xs text-slate-500">Quota {b.annualQuota} &bull; Used {b.usedDays} &bull; Pending {b.pendingDays}</p>
              </Card>
            );
          })}
        </div>
      )}

      <DataTable
        rows={requests}
        columns={columns}
        rowKey={(r) => r.id}
        exportFilename="eis-leave-requests.csv"
      />

      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader><h4 className="font-bold text-slate-900">Leave Policies</h4></CardHeader>
          <CardContent className="space-y-2.5 text-sm">
            {policies.map((p) => (
              <div key={p.code} className="flex items-center justify-between rounded-xl border border-slate-100 bg-slate-50/90 px-4 py-3">
                <div>
                  <p className="font-bold text-slate-900">{p.displayName} <span className="font-mono text-xs text-slate-500">({p.code})</span></p>
                  <p className="text-xs text-slate-500">{p.paid ? 'Paid Policy' : 'Unpaid Policy'} &bull; Carry max {p.carryForwardMax}d</p>
                </div>
                <span className="rounded-lg bg-indigo-50 px-2.5 py-1 text-xs font-extrabold text-indigo-700">{p.annualQuota}d / yr</span>
              </div>
            ))}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h4 className="font-bold text-slate-900">Public Holidays</h4>
            {isHr && <Button size="sm" variant="secondary" onClick={() => setHolModal(true)}><Plus className="h-3.5 w-3.5" />Add Holiday</Button>}
          </CardHeader>
          <CardContent className="space-y-2.5 text-sm">
            {holidays.length === 0 ? <p className="text-slate-500">No holidays configured.</p> : holidays.map((h) => (
              <div key={h.holidayDate} className="flex items-center justify-between rounded-xl border border-slate-100 bg-slate-50/90 px-4 py-3">
                <div>
                  <p className="font-bold text-slate-900">{h.name}</p>
                  <p className="font-mono text-xs text-slate-500">{h.holidayDate}</p>
                </div>
                {isHr && (
                  <Button size="sm" variant="ghost" onClick={() => void removeHoliday(h.holidayDate)}>
                    <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                  </Button>
                )}
              </div>
            ))}
          </CardContent>
        </Card>
      </div>

      <Modal open={reqModal} onClose={() => setReqModal(false)} title="Submit Leave Request">
        <form onSubmit={submitLeave} className="space-y-4">
          <Field label="Leave Policy">
            <Select value={reqForm.leaveType} onChange={(e) => setReqForm({ ...reqForm, leaveType: e.target.value })}>
              {policies.map((p) => <option key={p.code} value={p.code}>{p.displayName} ({p.annualQuota}d/yr)</option>)}
            </Select>
          </Field>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Start Date"><Input type="date" required value={reqForm.startDate} onChange={(e) => setReqForm({ ...reqForm, startDate: e.target.value })} /></Field>
            <Field label="End Date"><Input type="date" required value={reqForm.endDate} onChange={(e) => setReqForm({ ...reqForm, endDate: e.target.value })} /></Field>
          </div>
          <Field label="Supporting Document" hint="Upload a PDF/image or paste a reference URL">
            <div className="space-y-2">
              <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                <Upload className="h-3.5 w-3.5 text-indigo-600" />
                {uploading ? 'Uploading...' : 'Choose File to Upload'}
                <input
                  type="file"
                  accept=".pdf,.png,.jpg,.jpeg,.doc,.docx"
                  className="hidden"
                  onChange={async (e) => {
                    const file = e.target.files?.[0];
                    if (!file) return;
                    setUploading(true);
                    try {
                      const up = await apiUpload('leave', file);
                      setReqForm((prev) => ({ ...prev, attachmentPath: up.url }));
                    } catch (ex) {
                      setErr(ex instanceof Error ? ex.message : 'Upload failed');
                    } finally {
                      setUploading(false);
                    }
                  }}
                />
              </label>
              <Input
                placeholder="Uploaded path will appear here..."
                value={reqForm.attachmentPath}
                onChange={(e) => setReqForm({ ...reqForm, attachmentPath: e.target.value })}
              />
            </div>
          </Field>
          <Field label="Reason"><Textarea required value={reqForm.reason} onChange={(e) => setReqForm({ ...reqForm, reason: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setReqModal(false)}>Cancel</Button>
            <Button type="submit">Submit Request</Button>
          </div>
        </form>
      </Modal>

      <Modal open={holModal} onClose={() => setHolModal(false)} title="Add Public Holiday" maxWidth="max-w-md">
        <form onSubmit={addHoliday} className="space-y-4">
          <Field label="Holiday Date"><Input type="date" required value={holForm.holidayDate} onChange={(e) => setHolForm({ ...holForm, holidayDate: e.target.value })} /></Field>
          <Field label="Holiday Name"><Input required value={holForm.name} onChange={(e) => setHolForm({ ...holForm, name: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setHolModal(false)}>Cancel</Button>
            <Button type="submit">Save Holiday</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
