import { useEffect, useState } from 'react';
import { Activity, Check, Plus, Save, Settings, ShieldCheck, UserCheck, X } from 'lucide-react';
import type {
  AccountRequestRow,
  AuditEventRow,
  EmployeeView,
  HrUserRow,
  PasswordResetRequestRow,
  Role,
  SystemSetting,
  TaxBracket,
} from '@/types/eis';
import { api } from '@/lib/api';
import { formatDateTime } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input, Select } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

export function AccountRequestsPage({ onUpdated }: { onUpdated: () => void }) {
  const [tab, setTab] = useState<'accounts' | 'resets'>('accounts');
  const [rows, setRows] = useState<AccountRequestRow[]>([]);
  const [resetRows, setResetRows] = useState<PasswordResetRequestRow[]>([]);
  const [emps, setEmps] = useState<EmployeeView[]>([]);
  const [approveTarget, setApproveTarget] = useState<AccountRequestRow | null>(null);
  const [approveForm, setApproveForm] = useState({ employeeId: '', assignedRole: 'STAFF', note: '' });
  const [issuedCode, setIssuedCode] = useState<{ username: string; resetCode: string; expiresAt: string } | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    try {
      const [reqs, resets, e] = await Promise.all([
        api<AccountRequestRow[]>('/api/admin/account-requests'),
        api<PasswordResetRequestRow[]>('/api/admin/password-resets'),
        api<EmployeeView[]>('/api/employees'),
      ]);
      setRows(reqs);
      setResetRows(resets);
      setEmps(e);
      onUpdated();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Failed to load requests');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function approve(ev: React.FormEvent) {
    ev.preventDefault();
    if (!approveTarget) return;
    try {
      await api(`/api/admin/account-requests/${approveTarget.id}/approve`, {
        method: 'POST',
        body: JSON.stringify({
          employeeId: approveForm.employeeId ? Number(approveForm.employeeId) : null,
          assignedRole: approveForm.assignedRole,
          note: approveForm.note,
        }),
      });
      setMsg(`Approved ${approveTarget.username}.`);
      setApproveTarget(null);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Approval failed');
    }
  }

  async function reject(r: AccountRequestRow) {
    const note = window.prompt(`Reason for rejecting ${r.username}:`, 'Not verified');
    if (!note) return;
    try {
      await api(`/api/admin/account-requests/${r.id}/reject`, {
        method: 'POST',
        body: JSON.stringify({ note }),
      });
      setMsg(`Rejected ${r.username}.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Rejection failed');
    }
  }

  async function approveReset(r: PasswordResetRequestRow) {
    setErr(null);
    try {
      const res = await api<{ username: string; resetCode: string; expiresAt: string }>(
        `/api/admin/password-resets/${r.id}/approve`,
        { method: 'POST' },
      );
      setIssuedCode(res);
      setMsg(`Generated one-time reset code for ${res.username}.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Approval failed');
    }
  }

  async function rejectReset(r: PasswordResetRequestRow) {
    const note = window.prompt(`Reason for rejecting reset request for ${r.username}:`, 'Identity not verified');
    if (!note) return;
    try {
      await api(`/api/admin/password-resets/${r.id}/reject`, {
        method: 'POST',
        body: JSON.stringify({ note }),
      });
      setMsg(`Rejected password reset for ${r.username}.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Rejection failed');
    }
  }

  const columns: Column<AccountRequestRow>[] = [
    { key: 'user', header: 'Applicant', accessor: (r) => `${r.username} ${r.fullName}`, render: (r) => <div><p className="font-bold text-slate-900">{r.fullName} ({r.username})</p><p className="text-xs text-slate-500">{r.email} &bull; {r.phone}</p></div> },
    { key: 'code', header: 'Emp Code', accessor: (r) => r.employeeCode || '—' },
    { key: 'role', header: 'Requested Role', accessor: (r) => r.requestedRole, render: (r) => <Badge status={r.requestedRole} /> },
    { key: 'status', header: 'Status', accessor: (r) => r.status, render: (r) => <Badge status={r.status} /> },
    { key: 'created', header: 'Submitted', accessor: (r) => r.createdAt, render: (r) => formatDateTime(r.createdAt) },
    {
      key: 'actions', header: 'Decision', accessor: () => '',
      render: (r) => r.status === 'PENDING' ? (
        <div className="flex gap-1.5">
          <Button size="sm" variant="success" onClick={() => {
            const matched = emps.find((e) => e.employeeCode.toLowerCase() === r.employeeCode.toLowerCase());
            setApproveForm({ employeeId: matched ? String(matched.id) : '', assignedRole: r.requestedRole, note: 'Verified by Admin' });
            setApproveTarget(r);
          }}>
            <Check className="h-3.5 w-3.5" />Approve
          </Button>
          <Button size="sm" variant="danger" onClick={() => void reject(r)}><X className="h-3.5 w-3.5" />Reject</Button>
        </div>
      ) : <span className="text-xs text-slate-500">{r.decisionNote || 'Reviewed'}</span>,
    },
  ];

  const pendingCount = rows.filter((r) => r.status === 'PENDING').length;
  const pendingResetCount = resetRows.filter((r) => r.status === 'PENDING').length;

  const resetColumns: Column<PasswordResetRequestRow>[] = [
    { key: 'user', header: 'Username', accessor: (r) => r.username, render: (r) => <span className="font-bold text-slate-900">{r.username}</span> },
    { key: 'contact', header: 'Contact Info', accessor: (r) => r.contactInfo },
    { key: 'reason', header: 'Reason', accessor: (r) => r.reason || '—' },
    { key: 'status', header: 'Status', accessor: (r) => r.status, render: (r) => <Badge status={r.status} /> },
    { key: 'created', header: 'Requested', accessor: (r) => r.createdAt, render: (r) => formatDateTime(r.createdAt) },
    {
      key: 'actions', header: 'Decision', accessor: () => '',
      render: (r) => r.status === 'PENDING' ? (
        <div className="flex gap-1.5">
          <Button size="sm" variant="success" onClick={() => void approveReset(r)}>
            <Check className="h-3.5 w-3.5" />Issue Code
          </Button>
          <Button size="sm" variant="danger" onClick={() => void rejectReset(r)}>
            <X className="h-3.5 w-3.5" />Reject
          </Button>
        </div>
      ) : <span className="text-xs text-slate-500">{r.reviewedBy ? `By ${r.reviewedBy}` : 'Processed'}</span>,
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Access Verification"
        title="Account & Password Reset Requests"
        description="Verify employee identities, approve new login requests, and issue one-time password recovery codes."
        icon={UserCheck}
        actions={
          <Badge status={pendingCount + pendingResetCount > 0 ? 'PENDING' : 'INFO'}>
            {pendingCount + pendingResetCount} pending
          </Badge>
        }
      />

      <div className="inline-flex rounded-2xl border border-slate-200/80 bg-white p-1.5 shadow-xs">
        <Button size="sm" variant={tab === 'accounts' ? 'primary' : 'ghost'} onClick={() => setTab('accounts')}>
          New Accounts ({pendingCount} pending)
        </Button>
        <Button size="sm" variant={tab === 'resets' ? 'primary' : 'ghost'} onClick={() => setTab('resets')}>
          Password Resets ({pendingResetCount} pending)
        </Button>
      </div>

      {issuedCode && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-indigo-200 bg-indigo-50 p-4 text-sm text-indigo-900">
          <div>
            <p className="font-bold">One-Time Reset Code for <span className="underline">{issuedCode.username}</span></p>
            <p className="text-xs text-indigo-700">Share this code before {formatDateTime(issuedCode.expiresAt)}.</p>
          </div>
          <span className="rounded-xl bg-white px-4 py-2 font-mono text-lg font-extrabold tracking-widest text-indigo-700 shadow-xs border border-indigo-200">
            {issuedCode.resetCode}
          </span>
        </div>
      )}

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}
      {tab === 'accounts' ? (
        <DataTable rows={rows} columns={columns} rowKey={(r) => r.id} />
      ) : (
        <DataTable rows={resetRows} columns={resetColumns} rowKey={(r) => r.id} />
      )}

      <Modal open={approveTarget !== null} onClose={() => setApproveTarget(null)} title={`Approve Account — ${approveTarget?.username ?? ''}`} maxWidth="max-w-md">
        <form onSubmit={approve} className="space-y-4">
          <Field label="Assigned Role">
            <Select value={approveForm.assignedRole} onChange={(e) => setApproveForm({ ...approveForm, assignedRole: e.target.value })}>
              <option value="STAFF">STAFF</option>
              <option value="MANAGER">MANAGER</option>
              <option value="HR">HR</option>
              <option value="ADMIN">ADMIN</option>
            </Select>
          </Field>
          <Field label="Link Employee Record">
            <Select value={approveForm.employeeId} onChange={(e) => setApproveForm({ ...approveForm, employeeId: e.target.value })}>
              <option value="">-- Admin Only (No Employee Link) --</option>
              {emps.map((e) => <option key={e.id} value={e.id}>{e.fullName} ({e.employeeCode})</option>)}
            </Select>
          </Field>
          <Field label="Approval Note"><Input value={approveForm.note} onChange={(e) => setApproveForm({ ...approveForm, note: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setApproveTarget(null)}>Cancel</Button>
            <Button type="submit" variant="success">Approve &amp; Activate</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

export function AccountsPage() {
  const [users, setUsers] = useState<HrUserRow[]>([]);
  const [emps, setEmps] = useState<EmployeeView[]>([]);
  const [modal, setModal] = useState(false);
  const [form, setForm] = useState({ username: '', role: 'STAFF', employeeId: '', temporaryPassword: '', active: true });
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    try {
      const [u, e] = await Promise.all([api<HrUserRow[]>('/api/admin/users'), api<EmployeeView[]>('/api/employees')]);
      setUsers(u);
      setEmps(e);
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Failed to load accounts');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function submit(ev: React.FormEvent) {
    ev.preventDefault();
    try {
      await api('/api/admin/users', {
        method: 'POST',
        body: JSON.stringify({
          ...form,
          employeeId: form.employeeId ? Number(form.employeeId) : null,
        }),
      });
      setMsg('Account saved.');
      setModal(false);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Save failed');
    }
  }

  const columns: Column<HrUserRow>[] = [
    { key: 'user', header: 'Username', accessor: (r) => r.username, render: (r) => <span className="font-bold text-slate-900">{r.username}</span> },
    { key: 'role', header: 'Role', accessor: (r) => r.role, render: (r) => <Badge status={r.role} /> },
    { key: 'emp', header: 'Linked Employee ID', accessor: (r) => r.employeeId ?? 'Admin-only' },
    { key: 'status', header: 'Active', accessor: (r) => r.active ? 'ACTIVE' : 'INACTIVE', render: (r) => <Badge status={r.active ? 'ACTIVE' : 'INACTIVE'} /> },
    { key: 'pwd', header: 'Reset Flag', accessor: (r) => r.mustChangePassword ? 'Must Change' : 'OK' },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Security & RBAC"
        title="User Accounts"
        description="Provision system accounts, assign RBAC roles, link personnel records, and enforce password resets."
        icon={ShieldCheck}
        actions={<Button size="sm" onClick={() => setModal(true)}><Plus className="h-4 w-4" />Create / Update User</Button>}
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}
      <DataTable rows={users} columns={columns} rowKey={(r) => r.username} />
      <Modal open={modal} onClose={() => setModal(false)} title="Provision or Update Login Account" maxWidth="max-w-md">
        <form onSubmit={submit} className="space-y-4">
          <Field label="Username"><Input required value={form.username} onChange={(e) => setForm({ ...form, username: e.target.value })} /></Field>
          <Field label="Role">
            <Select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>
              <option value="STAFF">STAFF</option>
              <option value="MANAGER">MANAGER</option>
              <option value="HR">HR</option>
              <option value="ADMIN">ADMIN</option>
            </Select>
          </Field>
          <Field label="Linked Employee">
            <Select value={form.employeeId} onChange={(e) => setForm({ ...form, employeeId: e.target.value })}>
              <option value="">-- Admin-Only --</option>
              {emps.map((e) => <option key={e.id} value={e.id}>{e.fullName} ({e.employeeCode})</option>)}
            </Select>
          </Field>
          <Field label="Temporary Password" hint="Minimum 8 characters"><Input type="password" minLength={8} required value={form.temporaryPassword} onChange={(e) => setForm({ ...form, temporaryPassword: e.target.value })} /></Field>
          <label className="inline-flex items-center gap-2 text-sm">
            <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} /> Active
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setModal(false)}>Cancel</Button>
            <Button type="submit">Save Account</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

export function AuditLogPage() {
  const [rows, setRows] = useState<AuditEventRow[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);

  async function load(p = page) {
    const res = await api<{ content: AuditEventRow[]; totalPages: number }>(`/api/audit?page=${p}&size=25`);
    setRows(res.content);
    setTotalPages(Math.max(res.totalPages, 1));
  }

  useEffect(() => {
    void load(page);
  }, [page]);

  const columns: Column<AuditEventRow>[] = [
    { key: 'time', header: 'Timestamp', accessor: (r) => r.createdAt, render: (r) => formatDateTime(r.createdAt) },
    { key: 'actor', header: 'Actor', accessor: (r) => r.actor, render: (r) => <span className="font-bold text-slate-900">{r.actor}</span> },
    { key: 'action', header: 'Action', accessor: (r) => r.action, render: (r) => <span className="font-mono text-xs font-bold text-indigo-700">{r.action}</span> },
    { key: 'module', header: 'Module', accessor: (r) => r.module },
    { key: 'target', header: 'Target', accessor: (r) => r.target },
    { key: 'outcome', header: 'Outcome', accessor: (r) => r.outcome, render: (r) => <Badge status={r.outcome} /> },
    { key: 'details', header: 'Details', accessor: (r) => r.details },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Compliance & Traceability"
        title="Security & Operations Audit Log"
        description="Immutable paginated trail of logins, account approvals, employee changes, leave decisions, and payroll runs."
        icon={Activity}
      />

      <DataTable rows={rows} columns={columns} rowKey={(r) => r.id} exportFilename="eis-audit-log.csv" />
      <div className="flex items-center justify-end gap-2">
        <Button size="sm" variant="secondary" disabled={page <= 0} onClick={() => setPage((p) => p - 1)}>Previous</Button>
        <span className="rounded-lg bg-white px-3 py-1.5 text-xs font-bold text-slate-600 border border-slate-200">Page {page + 1} of {totalPages}</span>
        <Button size="sm" variant="secondary" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>Next</Button>
      </div>
    </div>
  );
}

export function SettingsPage({ role }: { role: Role }) {
  const isAdmin = role === 'ADMIN';
  const [settings, setSettings] = useState<SystemSetting[]>([]);
  const [brackets, setBrackets] = useState<TaxBracket[]>([]);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    try {
      const [s, b] = await Promise.all([
        api<SystemSetting[]>('/api/settings'),
        api<TaxBracket[]>('/api/settings/tax-brackets'),
      ]);
      setSettings(s);
      setBrackets(b);
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Failed to load settings');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function saveSetting(s: SystemSetting) {
    try {
      await api(`/api/settings/${encodeURIComponent(s.settingKey)}`, {
        method: 'PUT',
        body: JSON.stringify({ settingValue: s.settingValue, description: s.description }),
      });
      setMsg(`Saved ${s.settingKey}.`);
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Save failed');
    }
  }

  async function saveBracket(b: TaxBracket) {
    try {
      await api(`/api/settings/tax-brackets/${b.id}`, { method: 'PUT', body: JSON.stringify(b) });
      setMsg(`Updated tax bracket #${b.id}.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Bracket save failed');
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Platform Configuration"
        title="System Settings & Ethiopian Tax Brackets"
        description="Configure organization currency, pension contribution rates, overtime multipliers, and progressive tax schedules."
        icon={Settings}
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      <Card>
        <CardHeader><h4 className="font-bold text-slate-900">Organization &amp; Payroll Policies</h4></CardHeader>
        <CardContent className="space-y-3">
          {settings.map((s) => (
            <div key={s.settingKey} className="grid items-center gap-3 rounded-xl border border-slate-100 bg-slate-50/90 p-3.5 sm:grid-cols-12">
              <div className="sm:col-span-4">
                <p className="font-mono text-xs font-bold text-indigo-700">{s.settingKey}</p>
                <p className="text-xs text-slate-500">{s.description}</p>
              </div>
              <div className="sm:col-span-6">
                <Input
                  disabled={!isAdmin}
                  value={s.settingValue}
                  onChange={(e) => setSettings((prev) => prev.map((x) => x.settingKey === s.settingKey ? { ...x, settingValue: e.target.value } : x))}
                />
              </div>
              <div className="sm:col-span-2 flex justify-end">
                {isAdmin && (
                  <Button size="sm" onClick={() => void saveSetting(s)}><Save className="h-3.5 w-3.5" />Save</Button>
                )}
              </div>
            </div>
          ))}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div>
            <h4 className="font-bold text-slate-900">Ethiopian Progressive Income Tax Brackets</h4>
            <p className="text-xs text-slate-500">Tax = (Gross Taxable Income &times; Rate %) &minus; Deduction Amount</p>
          </div>
        </CardHeader>
        <CardContent className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 text-xs uppercase text-slate-500">
              <tr>
                <th className="py-2.5 pr-3">Min Income</th>
                <th className="py-2.5 pr-3">Max Income (blank = open)</th>
                <th className="py-2.5 pr-3">Rate %</th>
                <th className="py-2.5 pr-3">Deduction</th>
                <th className="py-2.5">Save</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {brackets.map((b) => (
                <tr key={b.id}>
                  <td className="py-2.5 pr-3"><Input type="number" step="0.01" value={b.minIncome} onChange={(e) => setBrackets((prev) => prev.map((x) => x.id === b.id ? { ...x, minIncome: Number(e.target.value) } : x))} /></td>
                  <td className="py-2.5 pr-3"><Input type="number" step="0.01" value={b.maxIncome ?? ''} onChange={(e) => setBrackets((prev) => prev.map((x) => x.id === b.id ? { ...x, maxIncome: e.target.value === '' ? null : Number(e.target.value) } : x))} /></td>
                  <td className="py-2.5 pr-3"><Input type="number" step="0.01" value={b.ratePercent} onChange={(e) => setBrackets((prev) => prev.map((x) => x.id === b.id ? { ...x, ratePercent: Number(e.target.value) } : x))} /></td>
                  <td className="py-2.5 pr-3"><Input type="number" step="0.01" value={b.deductionAmount} onChange={(e) => setBrackets((prev) => prev.map((x) => x.id === b.id ? { ...x, deductionAmount: Number(e.target.value) } : x))} /></td>
                  <td className="py-2.5"><Button size="sm" onClick={() => void saveBracket(b)}>Save</Button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </CardContent>
      </Card>
    </div>
  );
}
