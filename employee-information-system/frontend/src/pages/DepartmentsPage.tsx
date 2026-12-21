import { useEffect, useState } from 'react';
import { Building2, MapPin, Pencil, Plus, Trash2, Users } from 'lucide-react';
import type { DepartmentView, EmployeeView, Role } from '@/types/eis';
import { api } from '@/lib/api';
import { formatMoney } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input, Select, Textarea } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

export function DepartmentsPage({ role }: { role: Role }) {
  const canEdit = role === 'ADMIN' || role === 'HR';
  const [rows, setRows] = useState<DepartmentView[]>([]);
  const [emps, setEmps] = useState<EmployeeView[]>([]);
  const [modal, setModal] = useState<DepartmentView | 'new' | null>(null);
  const [form, setForm] = useState({
    code: '', name: '', description: '', location: '', budget: '0', headEmployeeId: '', active: true,
  });
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    try {
      const [d, e] = await Promise.all([
        api<DepartmentView[]>('/api/departments'),
        canEdit ? api<EmployeeView[]>('/api/employees') : Promise.resolve([]),
      ]);
      setRows(d);
      setEmps(e);
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Failed to load departments');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  function openNew() {
    setForm({ code: '', name: '', description: '', location: '', budget: '0', headEmployeeId: '', active: true });
    setModal('new');
  }

  function openEdit(d: DepartmentView) {
    setForm({
      code: d.code,
      name: d.name,
      description: d.description || '',
      location: d.location || '',
      budget: String(d.budget),
      headEmployeeId: d.headEmployeeId ? String(d.headEmployeeId) : '',
      active: d.active,
    });
    setModal(d);
  }

  async function submit(ev: React.FormEvent) {
    ev.preventDefault();
    setErr(null);
    const payload = {
      ...form,
      budget: Number(form.budget),
      headEmployeeId: form.headEmployeeId ? Number(form.headEmployeeId) : null,
    };
    try {
      if (modal === 'new') {
        await api('/api/departments', { method: 'POST', body: JSON.stringify(payload) });
        setMsg('Department created.');
      } else if (modal) {
        await api(`/api/departments/${modal.id}`, { method: 'PUT', body: JSON.stringify(payload) });
        setMsg('Department updated.');
      }
      setModal(null);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Save failed');
    }
  }

  async function remove(d: DepartmentView) {
    if (!window.confirm(`Delete department ${d.name}?`)) return;
    try {
      await api(`/api/departments/${d.id}`, { method: 'DELETE' });
      setMsg('Department removed.');
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Cannot delete department');
    }
  }

  const columns: Column<DepartmentView>[] = [
    { key: 'code', header: 'Code', accessor: (r) => r.code, render: (r) => <span className="font-mono text-xs font-bold text-indigo-700">{r.code}</span> },
    { key: 'name', header: 'Department', accessor: (r) => r.name, render: (r) => <div><p className="font-bold text-slate-900">{r.name}</p><p className="text-xs text-slate-500">{r.location || 'Main Campus'}</p></div> },
    { key: 'head', header: 'Department Head', accessor: (r) => r.headEmployeeName || 'Unassigned' },
    { key: 'count', header: 'Active Staff', accessor: (r) => r.activeEmployees, align: 'right' },
    { key: 'payroll', header: 'Monthly Salaries', accessor: (r) => r.monthlySalaryTotal, align: 'right', render: (r) => formatMoney(r.monthlySalaryTotal) },
    { key: 'budget', header: 'Annual Budget', accessor: (r) => r.budget, align: 'right', render: (r) => formatMoney(r.budget) },
    { key: 'status', header: 'Status', accessor: (r) => r.active ? 'ACTIVE' : 'INACTIVE', render: (r) => <Badge status={r.active ? 'ACTIVE' : 'INACTIVE'} /> },
    ...(canEdit ? [{
      key: 'actions', header: 'Actions', accessor: () => '',
      render: (r: DepartmentView) => (
        <div className="flex gap-1.5">
          <Button size="sm" variant="secondary" onClick={() => openEdit(r)} title="Edit"><Pencil className="h-3.5 w-3.5" /></Button>
          <Button size="sm" variant="secondary" onClick={() => void remove(r)} title="Delete"><Trash2 className="h-3.5 w-3.5 text-rose-600" /></Button>
        </div>
      ),
    }] : []),
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Organization Structure"
        title="Departments & Budgets"
        description="Monitor organizational units, leadership heads, active headcounts, and annual salary budgets."
        icon={Building2}
        actions={canEdit && <Button size="sm" onClick={openNew}><Plus className="h-4 w-4" />Add Department</Button>}
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      {rows.length > 0 && (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {rows.map((d) => {
            const annualRunRate = Number(d.monthlySalaryTotal || 0) * 12;
            const budgetNum = Number(d.budget || 0);
            const pct = budgetNum > 0 ? Math.min(100, Math.round((annualRunRate / budgetNum) * 100)) : 0;
            return (
              <Card key={d.id} className="p-5 space-y-3 hover:-translate-y-0.5">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="font-mono text-[11px] font-bold text-indigo-600">{d.code}</span>
                    <h4 className="text-base font-extrabold text-slate-900">{d.name}</h4>
                  </div>
                  <Badge status={d.active ? 'ACTIVE' : 'INACTIVE'} />
                </div>
                <div className="flex items-center justify-between text-xs text-slate-500">
                  <span className="inline-flex items-center gap-1"><MapPin className="h-3.5 w-3.5" />{d.location || 'Main Office'}</span>
                  <span className="inline-flex items-center gap-1 font-semibold text-slate-700"><Users className="h-3.5 w-3.5 text-blue-600" />{d.activeEmployees} staff</span>
                </div>
                <div className="space-y-1">
                  <div className="flex justify-between text-[11px] font-semibold">
                    <span className="text-slate-500">Annualized Run-Rate</span>
                    <span className={pct > 90 ? 'text-rose-600' : 'text-slate-700'}>{pct}% of budget</span>
                  </div>
                  <div className="h-2 overflow-hidden rounded-full bg-slate-100">
                    <div
                      className={`h-full rounded-full ${pct > 90 ? 'bg-rose-500' : 'bg-gradient-to-r from-blue-600 to-indigo-600'}`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                </div>
                <p className="text-xs text-slate-500 truncate">Head: <strong className="text-slate-700">{d.headEmployeeName || 'Unassigned'}</strong></p>
              </Card>
            );
          })}
        </div>
      )}

      <DataTable
        rows={rows}
        columns={columns}
        rowKey={(r) => r.id}
        exportFilename="eis-departments.csv"
      />

      <Modal open={modal !== null} onClose={() => setModal(null)} title={modal === 'new' ? 'Create Department' : 'Edit Department'}>
        <form onSubmit={submit} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Department Code"><Input required value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} /></Field>
            <Field label="Department Name"><Input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} /></Field>
            <Field label="Location"><Input value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} /></Field>
            <Field label="Annual Budget"><Input type="number" step="0.01" required value={form.budget} onChange={(e) => setForm({ ...form, budget: e.target.value })} /></Field>
          </div>
          <Field label="Department Head">
            <Select value={form.headEmployeeId} onChange={(e) => setForm({ ...form, headEmployeeId: e.target.value })}>
              <option value="">-- Unassigned --</option>
              {emps.map((e) => <option key={e.id} value={e.id}>{e.fullName} ({e.employeeCode})</option>)}
            </Select>
          </Field>
          <Field label="Description"><Textarea value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} /></Field>
          <label className="inline-flex items-center gap-2 text-sm font-medium text-slate-700">
            <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />
            Active Department
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setModal(null)}>Cancel</Button>
            <Button type="submit">Save Department</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
