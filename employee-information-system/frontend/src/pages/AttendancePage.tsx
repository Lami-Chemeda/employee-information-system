import { useEffect, useState } from 'react';
import { CalendarClock, Clock, Flag, LogIn, LogOut, Pencil } from 'lucide-react';
import type { AuthSession, WorkShift } from '@/types/eis';
import { api } from '@/lib/api';
import { formatDateTime } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

interface AttendanceRow {
  id: number;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  workDate: string;
  checkIn: string | null;
  checkOut: string | null;
  workedMinutes: number;
  lateMinutes: number;
  overtimeMinutes: number;
  status: string;
  notes: string;
}

export function AttendancePage({ session }: { session: AuthSession }) {
  const isHr = session.role === 'ADMIN' || session.role === 'HR';
  const [from, setFrom] = useState(() => new Date(Date.now() - 30 * 86400000).toISOString().slice(0, 10));
  const [to, setTo] = useState(() => new Date().toISOString().slice(0, 10));
  const [rows, setRows] = useState<AttendanceRow[]>([]);
  const [shifts, setShifts] = useState<WorkShift[]>([]);
  const [editRow, setEditRow] = useState<AttendanceRow | null>(null);
  const [editForm, setEditForm] = useState({ checkIn: '', checkOut: '', notes: '' });
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    setErr(null);
    try {
      const [a, s] = await Promise.all([
        api<AttendanceRow[]>(`/api/attendance?from=${from}&to=${to}`),
        api<WorkShift[]>('/api/attendance/shifts'),
      ]);
      setRows(a);
      setShifts(s);
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Failed to load attendance');
    }
  }

  useEffect(() => {
    void load();
  }, [from, to]);

  async function clock(action: 'check-in' | 'check-out') {
    setErr(null);
    setMsg(null);
    try {
      await api(`/api/attendance/${action}`, { method: 'POST' });
      setMsg(action === 'check-in' ? 'Checked in for today.' : 'Checked out for today.');
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Clock action failed');
    }
  }

  async function flagMissed() {
    try {
      const res = await api<{ flagged: number }>('/api/attendance/flag-missed', { method: 'POST' });
      setMsg(`Flagged ${res.flagged} prior unclosed check-in record(s).`);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Operation failed');
    }
  }

  async function saveCorrection(ev: React.FormEvent) {
    ev.preventDefault();
    if (!editRow) return;
    try {
      await api(`/api/attendance/${editRow.id}`, {
        method: 'PUT',
        body: JSON.stringify({
          checkIn: editForm.checkIn,
          checkOut: editForm.checkOut || null,
          notes: editForm.notes,
        }),
      });
      setMsg('Attendance record updated.');
      setEditRow(null);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Update failed');
    }
  }

  const columns: Column<AttendanceRow>[] = [
    { key: 'date', header: 'Work Date', accessor: (r) => r.workDate, render: (r) => <span className="font-mono text-xs font-semibold">{r.workDate}</span> },
    { key: 'emp', header: 'Employee', accessor: (r) => `${r.employeeCode} ${r.employeeName}`, render: (r) => <div><p className="font-bold text-slate-900">{r.employeeName}</p><p className="text-xs text-slate-500">{r.employeeCode}</p></div> },
    { key: 'in', header: 'Check In', accessor: (r) => r.checkIn, render: (r) => formatDateTime(r.checkIn) },
    { key: 'out', header: 'Check Out', accessor: (r) => r.checkOut, render: (r) => formatDateTime(r.checkOut) },
    { key: 'worked', header: 'Worked (m)', accessor: (r) => r.workedMinutes, align: 'right' },
    { key: 'late', header: 'Late / OT (m)', accessor: (r) => r.lateMinutes, align: 'right', render: (r) => `${r.lateMinutes} / ${r.overtimeMinutes}` },
    { key: 'status', header: 'Status', accessor: (r) => r.status, render: (r) => <Badge status={r.status} /> },
    ...(isHr ? [{
      key: 'actions', header: 'Correct', accessor: () => '',
      render: (r: AttendanceRow) => (
        <Button size="sm" variant="secondary" onClick={() => {
          setEditForm({
            checkIn: r.checkIn ? r.checkIn.slice(0, 16) : `${r.workDate}T08:00`,
            checkOut: r.checkOut ? r.checkOut.slice(0, 16) : '',
            notes: r.notes || '',
          });
          setEditRow(r);
        }}>
          <Pencil className="h-3.5 w-3.5" />
        </Button>
      ),
    }] : []),
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Time & Shifts"
        title="Attendance & Shift Tracking"
        description="Daily check-in/out logs, lateness detection, break deductions, overtime capture, and HR corrections."
        icon={CalendarClock}
        actions={
          <>
            {session.employeeId && (
              <>
                <Button size="sm" variant="success" onClick={() => void clock('check-in')}>
                  <LogIn className="h-4 w-4" />Check In Now
                </Button>
                <Button size="sm" onClick={() => void clock('check-out')}>
                  <LogOut className="h-4 w-4" />Check Out Now
                </Button>
              </>
            )}
            {isHr && (
              <Button size="sm" variant="secondary" onClick={() => void flagMissed()}>
                <Flag className="h-4 w-4 text-amber-600" />Flag Missed Checkouts
              </Button>
            )}
          </>
        }
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      <div className="grid gap-4 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader>
            <div className="flex items-center gap-2">
              <Clock className="h-5 w-5 text-indigo-600" />
              <h4 className="font-bold text-slate-900">Filter Attendance Period</h4>
            </div>
            <Badge status="INFO">{rows.length} record{rows.length === 1 ? '' : 's'}</Badge>
          </CardHeader>
          <CardContent className="flex flex-wrap items-end gap-4">
            <Field label="From Date"><Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></Field>
            <Field label="To Date"><Input type="date" value={to} onChange={(e) => setTo(e.target.value)} /></Field>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><h4 className="font-bold text-slate-900">Active Shift Policy</h4></CardHeader>
          <CardContent className="space-y-2 text-sm">
            {shifts.map((s) => (
              <div key={s.id} className="rounded-xl border border-slate-100 border-l-4 border-l-blue-600 bg-slate-50/90 p-3.5">
                <p className="font-bold text-slate-900">{s.name}</p>
                <p className="mt-0.5 text-xs text-slate-600">
                  {s.startTime} &ndash; {s.endTime} &bull; Grace {s.graceMinutes}m &bull; Break {s.breakMinutes}m
                </p>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>

      <DataTable rows={rows} columns={columns} rowKey={(r) => r.id} exportFilename="eis-attendance.csv" />

      <Modal open={editRow !== null} onClose={() => setEditRow(null)} title="Correct Attendance Record" maxWidth="max-w-md">
        <form onSubmit={saveCorrection} className="space-y-4">
          <Field label="Check In (ISO DateTime)"><Input type="datetime-local" required value={editForm.checkIn} onChange={(e) => setEditForm({ ...editForm, checkIn: e.target.value })} /></Field>
          <Field label="Check Out (Optional)"><Input type="datetime-local" value={editForm.checkOut} onChange={(e) => setEditForm({ ...editForm, checkOut: e.target.value })} /></Field>
          <Field label="Correction Note"><Input required value={editForm.notes} onChange={(e) => setEditForm({ ...editForm, notes: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setEditRow(null)}>Cancel</Button>
            <Button type="submit">Save Correction</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
