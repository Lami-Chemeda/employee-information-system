import { useEffect, useState } from 'react';
import { Briefcase, CheckSquare, Eye, Plus, Square, TrendingUp, Upload, UserMinus, UserPen, Trash2, Users } from 'lucide-react';
import { Card } from '@/components/ui/Card';
import { PageHeader } from '@/components/ui/PageHeader';
import type { DepartmentView, EmployeeView, LeaveBalanceView, OnboardingTask, Role } from '@/types/eis';
import { api, apiUpload } from '@/lib/api';
import { formatMoney } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input, Select } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { FaceCapture } from '@/components/FaceCapture';

export function EmployeesPage({ role }: { role: Role }) {
  const canEdit = role === 'ADMIN' || role === 'HR';
  const [rows, setRows] = useState<EmployeeView[]>([]);
  const [depts, setDepts] = useState<DepartmentView[]>([]);
  const [includeTerminated, setIncludeTerminated] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  const [empModal, setEmpModal] = useState<EmployeeView | 'new' | null>(null);
  const [empForm, setEmpForm] = useState({
    employeeCode: '', firstName: '', lastName: '', city: '', address: '', phone: '',
    salary: '0', dateOfBirth: '', age: '25', sex: 'M', contractType: 'FULL_TIME',
    emergencyContactName: '', emergencyContactPhone: '', photoPath: '', email: '', loginUsername: '', temporaryPassword: '',
  });

  const [hrModal, setHrModal] = useState<EmployeeView | null>(null);
  const [hrForm, setHrForm] = useState({
    jobTitle: '', departmentId: '', hireDate: '', probationEndDate: '',
    employmentStatus: 'ACTIVE', email: '', managerId: '', bankAccount: '', tinNumber: '',
  });
  const [photoUploading, setPhotoUploading] = useState(false);
  const [faceDescriptor, setFaceDescriptor] = useState<number[] | null>(null);

  const [salModal, setSalModal] = useState<EmployeeView | null>(null);
  const [salForm, setSalForm] = useState({
    newSalary: '', effectiveDate: new Date().toISOString().slice(0, 10), reason: '',
  });

  const [offModal, setOffModal] = useState<EmployeeView | null>(null);
  const [offForm, setOffForm] = useState({
    terminationDate: new Date().toISOString().slice(0, 10), reason: '',
  });

  const [viewEmp, setViewEmp] = useState<EmployeeView | null>(null);
  const [viewTab, setViewTab] = useState<'overview' | 'salary' | 'leave' | 'onboarding'>('overview');
  const [viewSalaryHist, setViewSalaryHist] = useState<Array<{ id: number; previousSalary: number; newSalary: number; effectiveDate: string; reason: string }>>([]);
  const [viewBalances, setViewBalances] = useState<LeaveBalanceView[]>([]);
  const [viewOnboarding, setViewOnboarding] = useState<OnboardingTask[]>([]);
  const [newTaskTitle, setNewTaskTitle] = useState('');

  async function load() {
    setErr(null);
    try {
      const [emps, dList] = await Promise.all([
        api<EmployeeView[]>(`/api/employees?includeTerminated=${includeTerminated}`),
        api<DepartmentView[]>('/api/departments'),
      ]);
      setRows(emps);
      setDepts(dList);
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Failed to load employees');
    }
  }

  useEffect(() => {
    void load();
  }, [includeTerminated]);

  function openNewEmp() {
    setFaceDescriptor(null);
    setEmpForm({
      employeeCode: '', firstName: '', lastName: '', city: '', address: '', phone: '',
      salary: '0', dateOfBirth: '', age: '25', sex: 'M', contractType: 'FULL_TIME',
      emergencyContactName: '', emergencyContactPhone: '', photoPath: '', email: '', loginUsername: '', temporaryPassword: '',
    });
    setEmpModal('new');
  }

  function openEditEmp(e: EmployeeView) {
    setFaceDescriptor(null);
    setEmpForm({
      employeeCode: e.employeeCode || '',
      firstName: e.firstName,
      lastName: e.lastName,
      city: e.city,
      address: e.address || '',
      phone: e.phone,
      salary: String(e.salary),
      dateOfBirth: e.dateOfBirth || '',
      age: String(e.age || 25),
      sex: e.sex,
      contractType: e.contractType,
      emergencyContactName: e.emergencyContactName || '',
      emergencyContactPhone: e.emergencyContactPhone || '',
      photoPath: e.photoPath || '',
      email: e.email || '',
      loginUsername: '',
      temporaryPassword: '',
    });
    setEmpModal(e);
  }

  function openHrProfile(e: EmployeeView) {
    setHrForm({
      jobTitle: e.jobTitle || '',
      departmentId: e.departmentId ? String(e.departmentId) : '',
      hireDate: e.hireDate || '',
      probationEndDate: e.probationEndDate || '',
      employmentStatus: e.employmentStatus || 'ACTIVE',
      email: e.email || '',
      managerId: e.managerId ? String(e.managerId) : '',
      bankAccount: e.bankAccount || '',
      tinNumber: e.tinNumber || '',
    });
    setHrModal(e);
  }

  async function openFullView(e: EmployeeView) {
    setViewEmp(e);
    setViewTab('overview');
    try {
      const [sal, bal, onb] = await Promise.all([
        api<Array<{ id: number; previousSalary: number; newSalary: number; effectiveDate: string; reason: string }>>(`/api/employees/${e.id}/salary-history`),
        api<LeaveBalanceView[]>(`/api/leave/balances?employeeId=${e.id}`),
        api<OnboardingTask[]>(`/api/employees/${e.id}/onboarding`),
      ]);
      setViewSalaryHist(sal);
      setViewBalances(bal);
      setViewOnboarding(onb);
    } catch {
      setViewSalaryHist([]);
      setViewBalances([]);
      setViewOnboarding([]);
    }
  }

  async function saveEmployee(ev: React.FormEvent) {
    ev.preventDefault();
    setErr(null);
    const payload = {
      ...empForm,
      salary: Number(empForm.salary),
      age: empForm.age ? Number(empForm.age) : null,
      dateOfBirth: empForm.dateOfBirth || null,
      email: empForm.email.trim() || null,
      loginUsername: empForm.loginUsername.trim() || null,
      temporaryPassword: empForm.temporaryPassword || null,
      faceDescriptor,
      faceConsentGiven: faceDescriptor !== null,
    };
    try {
      if (empModal === 'new') {
        await api('/api/employees', { method: 'POST', body: JSON.stringify(payload) });
        setMsg(role === 'ADMIN'
          ? `Employee and active STAFF login created. Username: ${empForm.loginUsername}. Share the temporary password securely; the employee must change it at first sign-in.`
          : 'Employee created.');
      } else if (empModal) {
        await api(`/api/employees/${empModal.id}`, { method: 'PUT', body: JSON.stringify(payload) });
        setMsg('Employee updated.');
      }
      setEmpModal(null);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Save failed');
    }
  }

  async function saveHrProfile(ev: React.FormEvent) {
    ev.preventDefault();
    if (!hrModal) return;
    setErr(null);
    try {
      await api(`/api/employees/${hrModal.id}/profile`, {
        method: 'PUT',
        body: JSON.stringify({
          jobTitle: hrForm.jobTitle,
          departmentId: hrForm.departmentId ? Number(hrForm.departmentId) : null,
          departmentName: depts.find((d) => String(d.id) === hrForm.departmentId)?.name || '',
          hireDate: hrForm.hireDate || null,
          probationEndDate: hrForm.probationEndDate || null,
          employmentStatus: hrForm.employmentStatus,
          email: hrForm.email,
          managerId: hrForm.managerId ? Number(hrForm.managerId) : null,
          bankAccount: hrForm.bankAccount,
          tinNumber: hrForm.tinNumber,
        }),
      });
      setMsg('HR profile assignment updated.');
      setHrModal(null);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Profile update failed');
    }
  }

  async function submitSalaryRevision(ev: React.FormEvent) {
    ev.preventDefault();
    if (!salModal) return;
    try {
      await api(`/api/employees/${salModal.id}/salary-revisions`, {
        method: 'POST',
        body: JSON.stringify({
          newSalary: Number(salForm.newSalary),
          effectiveDate: salForm.effectiveDate,
          reason: salForm.reason,
        }),
      });
      setMsg('Salary revised and logged.');
      setSalModal(null);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Revision failed');
    }
  }

  async function submitOffboard(ev: React.FormEvent) {
    ev.preventDefault();
    if (!offModal) return;
    try {
      await api(`/api/employees/${offModal.id}/offboard`, {
        method: 'POST',
        body: JSON.stringify(offForm),
      });
      setMsg(`Employee ${offModal.fullName} offboarded.`);
      setOffModal(null);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Offboarding failed');
    }
  }

  async function handleDelete(e: EmployeeView) {
    if (!window.confirm(`Permanently delete ${e.fullName}? This fails safely if historical records exist.`)) return;
    try {
      await api(`/api/employees/${e.id}`, { method: 'DELETE' });
      setMsg(`Deleted ${e.fullName}.`);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Delete blocked');
    }
  }

  const columns: Column<EmployeeView>[] = [
    { key: 'code', header: 'Code', accessor: (r) => r.employeeCode, render: (r) => <span className="font-mono text-xs font-semibold">{r.employeeCode}</span> },
    {
      key: 'name', header: 'Employee', accessor: (r) => r.fullName,
      render: (r) => {
        const initials = `${r.firstName.charAt(0)}${r.lastName.charAt(0)}`.toUpperCase();
        return (
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-blue-600 to-indigo-600 text-xs font-bold text-white shadow-xs">
              {initials}
            </div>
            <div>
              <p className="font-bold text-slate-900">{r.fullName}</p>
              <p className="text-xs text-slate-500">{r.email || r.phone}</p>
            </div>
          </div>
        );
      },
    },
    { key: 'job', header: 'Job & Department', accessor: (r) => `${r.jobTitle} ${r.departmentName}`, render: (r) => <div><p>{r.jobTitle || '—'}</p><p className="text-xs text-slate-500">{r.departmentName || 'Unassigned'}</p></div> },
    { key: 'contract', header: 'Contract', accessor: (r) => r.contractType, render: (r) => <Badge status={r.contractType} /> },
    { key: 'salary', header: 'Base Salary', accessor: (r) => r.salary, align: 'right', render: (r) => <span className="font-semibold">{formatMoney(r.salary)}</span> },
    { key: 'status', header: 'Status', accessor: (r) => r.employmentStatus, render: (r) => <Badge status={r.employmentStatus} /> },
    {
      key: 'actions', header: 'Actions', accessor: () => '',
      render: (r) => (
        <div className="flex flex-wrap gap-1.5">
          <Button size="sm" variant="secondary" onClick={() => void openFullView(r)} title="Full Profile"><Eye className="h-3.5 w-3.5" /></Button>
          {canEdit && (
            <>
              <Button size="sm" variant="secondary" onClick={() => openEditEmp(r)} title="Edit Employee"><UserPen className="h-3.5 w-3.5" /></Button>
              <Button size="sm" variant="secondary" onClick={() => openHrProfile(r)} title="HR Assignment"><Briefcase className="h-3.5 w-3.5" /></Button>
              <Button size="sm" variant="secondary" onClick={() => { setSalForm({ newSalary: String(r.salary), effectiveDate: new Date().toISOString().slice(0, 10), reason: '' }); setSalModal(r); }} title="Revise Salary"><TrendingUp className="h-3.5 w-3.5" /></Button>
              {!r.deleted && (
                <Button size="sm" variant="secondary" onClick={() => { setOffForm({ terminationDate: new Date().toISOString().slice(0, 10), reason: '' }); setOffModal(r); }} title="Offboard"><UserMinus className="h-3.5 w-3.5 text-amber-600" /></Button>
              )}
              <Button size="sm" variant="secondary" onClick={() => void handleDelete(r)} title="Delete"><Trash2 className="h-3.5 w-3.5 text-rose-600" /></Button>
            </>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-5">
      <PageHeader
        eyebrow="Workforce Directory"
        title="Employees & HR Profiles"
        description="Manage employee records, HR assignments, reporting lines, compensation revisions, and offboarding."
        icon={Users}
        actions={
          canEdit && (
            <Button size="sm" onClick={openNewEmp}>
              <Plus className="h-4 w-4" />
              Add Employee
            </Button>
          )
        }
      />

      <div className="grid gap-4 sm:grid-cols-3">
        <Card className="p-4 border-l-4 border-l-blue-600">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Visible Employees</p>
          <p className="mt-1 text-2xl font-extrabold text-slate-900 tabular-nums">{rows.length}</p>
        </Card>
        <Card className="p-4 border-l-4 border-l-emerald-500">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Active Staff</p>
          <p className="mt-1 text-2xl font-extrabold text-emerald-700 tabular-nums">
            {rows.filter((r) => r.employmentStatus === 'ACTIVE').length}
          </p>
        </Card>
        <Card className="p-4 border-l-4 border-l-indigo-500">
          <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">Departments Represented</p>
          <p className="mt-1 text-2xl font-extrabold text-indigo-700 tabular-nums">
            {new Set(rows.map((r) => r.departmentName).filter(Boolean)).size}
          </p>
        </Card>
      </div>

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      <DataTable
        rows={rows}
        columns={columns}
        rowKey={(r) => r.id}
        searchPlaceholder="Search by name, code, city, department..."
        exportFilename="eis-employees.csv"
        actions={
          <>
            {canEdit && (
              <label className="inline-flex items-center gap-2 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700">
                <input type="checkbox" checked={includeTerminated} onChange={(e) => setIncludeTerminated(e.target.checked)} />
                Show Offboarded
              </label>
            )}
            {canEdit && (
              <Button size="sm" onClick={openNewEmp}>
                <Plus className="h-4 w-4" />
                Add Employee
              </Button>
            )}
          </>
        }
      />

      <Modal open={empModal !== null} onClose={() => setEmpModal(null)} title={empModal === 'new' ? 'Add Employee' : 'Edit Employee'}>
        <form onSubmit={saveEmployee} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <Field label="Employee Code" hint="Auto-generated if blank"><Input value={empForm.employeeCode} onChange={(e) => setEmpForm({ ...empForm, employeeCode: e.target.value })} /></Field>
            <Field label="First Name"><Input required value={empForm.firstName} onChange={(e) => setEmpForm({ ...empForm, firstName: e.target.value })} /></Field>
            <Field label="Last Name"><Input required value={empForm.lastName} onChange={(e) => setEmpForm({ ...empForm, lastName: e.target.value })} /></Field>
          </div>
          <div className="grid gap-4 sm:grid-cols-3">
            <Field label="City"><Input required value={empForm.city} onChange={(e) => setEmpForm({ ...empForm, city: e.target.value })} /></Field>
            <Field label="Phone"><Input required value={empForm.phone} onChange={(e) => setEmpForm({ ...empForm, phone: e.target.value })} /></Field>
            <Field label="Base Salary"><Input type="number" step="0.01" required value={empForm.salary} onChange={(e) => setEmpForm({ ...empForm, salary: e.target.value })} /></Field>
          </div>
          <Field label="Street Address"><Input value={empForm.address} onChange={(e) => setEmpForm({ ...empForm, address: e.target.value })} /></Field>
          <div className="grid gap-4 sm:grid-cols-4">
            <Field label="Date of Birth"><Input type="date" value={empForm.dateOfBirth} onChange={(e) => setEmpForm({ ...empForm, dateOfBirth: e.target.value })} /></Field>
            <Field label="Age"><Input type="number" value={empForm.age} onChange={(e) => setEmpForm({ ...empForm, age: e.target.value })} /></Field>
            <Field label="Sex">
              <Select value={empForm.sex} onChange={(e) => setEmpForm({ ...empForm, sex: e.target.value })}>
                <option value="M">M</option>
                <option value="F">F</option>
              </Select>
            </Field>
            <Field label="Contract Type">
              <Select value={empForm.contractType} onChange={(e) => setEmpForm({ ...empForm, contractType: e.target.value })}>
                <option value="FULL_TIME">FULL_TIME</option>
                <option value="PART_TIME">PART_TIME</option>
                <option value="CONTRACT">CONTRACT</option>
                <option value="INTERN">INTERN</option>
              </Select>
            </Field>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Emergency Contact Name"><Input value={empForm.emergencyContactName} onChange={(e) => setEmpForm({ ...empForm, emergencyContactName: e.target.value })} /></Field>
            <Field label="Emergency Contact Phone"><Input value={empForm.emergencyContactPhone} onChange={(e) => setEmpForm({ ...empForm, emergencyContactPhone: e.target.value })} /></Field>
          </div>
          {role === 'ADMIN' && empModal === 'new' && (
            <div className="space-y-3 rounded-2xl border border-blue-100 bg-blue-50/60 p-4">
              <div>
                <h3 className="text-sm font-bold text-slate-900">Employee Login Account</h3>
                <p className="mt-1 text-xs text-slate-600">This creates an active STAFF login. Share the username and temporary password with the employee; they must change the password at first sign-in.</p>
              </div>
              <div className="grid gap-3 sm:grid-cols-3">
                <Field label="Work Email"><Input type="email" required value={empForm.email} onChange={(e) => setEmpForm({ ...empForm, email: e.target.value })} /></Field>
                <Field label="Login Username" hint="3–23 letters, numbers, . _ -"><Input required maxLength={23} pattern="[A-Za-z0-9._-]{3,23}" value={empForm.loginUsername} onChange={(e) => setEmpForm({ ...empForm, loginUsername: e.target.value })} /></Field>
                <Field label="Temporary Password" hint="Employee must change this at first login"><Input type="password" required minLength={8} maxLength={255} value={empForm.temporaryPassword} onChange={(e) => setEmpForm({ ...empForm, temporaryPassword: e.target.value })} /></Field>
              </div>
            </div>
          )}
          <Field label="Employee Photo" hint="Upload JPG/PNG/WebP portrait or enter path">
            <div className="flex flex-wrap items-center gap-3">
              <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                <Upload className="h-3.5 w-3.5 text-indigo-600" />
                {photoUploading ? 'Uploading...' : 'Upload Photo'}
                <input
                  type="file"
                  accept="image/*"
                  className="hidden"
                  onChange={async (e) => {
                    const file = e.target.files?.[0];
                    if (!file) return;
                    setPhotoUploading(true);
                    try {
                      const up = await apiUpload('photos', file);
                      setEmpForm((prev) => ({ ...prev, photoPath: up.url }));
                    } catch (ex) {
                      setErr(ex instanceof Error ? ex.message : 'Photo upload failed');
                    } finally {
                      setPhotoUploading(false);
                    }
                  }}
                />
              </label>
              <Input className="flex-1 min-w-[200px]" placeholder="/api/files/view/photos/..." value={empForm.photoPath} onChange={(e) => setEmpForm({ ...empForm, photoPath: e.target.value })} />
            </div>
          </Field>
          <FaceCapture
            requireConsent
            captured={Boolean(faceDescriptor?.length)}
            onCapture={(descriptor) => setFaceDescriptor(descriptor.length === 128 ? descriptor : null)}
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setEmpModal(null)}>Cancel</Button>
            <Button type="submit" disabled={empModal === 'new' && !faceDescriptor?.length}>Save Employee</Button>
          </div>
        </form>
      </Modal>

      <Modal open={hrModal !== null} onClose={() => setHrModal(null)} title={`HR Assignment — ${hrModal?.fullName ?? ''}`}>
        <form onSubmit={saveHrProfile} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Job Title"><Input value={hrForm.jobTitle} onChange={(e) => setHrForm({ ...hrForm, jobTitle: e.target.value })} /></Field>
            <Field label="Work Email"><Input type="email" value={hrForm.email} onChange={(e) => setHrForm({ ...hrForm, email: e.target.value })} /></Field>
            <Field label="Department">
              <Select value={hrForm.departmentId} onChange={(e) => setHrForm({ ...hrForm, departmentId: e.target.value })}>
                <option value="">-- Unassigned --</option>
                {depts.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </Select>
            </Field>
            <Field label="Reporting Manager">
              <Select value={hrForm.managerId} onChange={(e) => setHrForm({ ...hrForm, managerId: e.target.value })}>
                <option value="">-- None --</option>
                {rows.filter((x) => x.id !== hrModal?.id).map((m) => <option key={m.id} value={m.id}>{m.fullName} ({m.employeeCode})</option>)}
              </Select>
            </Field>
            <Field label="Hire Date"><Input type="date" value={hrForm.hireDate} onChange={(e) => setHrForm({ ...hrForm, hireDate: e.target.value })} /></Field>
            <Field label="Probation End Date"><Input type="date" value={hrForm.probationEndDate} onChange={(e) => setHrForm({ ...hrForm, probationEndDate: e.target.value })} /></Field>
            <Field label="Bank Account Number"><Input placeholder="e.g. CBE 1000..." value={hrForm.bankAccount} onChange={(e) => setHrForm({ ...hrForm, bankAccount: e.target.value })} /></Field>
            <Field label="TIN (Taxpayer ID)"><Input placeholder="e.g. 0012345678" value={hrForm.tinNumber} onChange={(e) => setHrForm({ ...hrForm, tinNumber: e.target.value })} /></Field>
          </div>
          <Field label="Employment Status">
            <Select value={hrForm.employmentStatus} onChange={(e) => setHrForm({ ...hrForm, employmentStatus: e.target.value })}>
              <option value="ACTIVE">ACTIVE</option>
              <option value="ON_LEAVE">ON_LEAVE</option>
              <option value="INACTIVE">INACTIVE</option>
              <option value="TERMINATED">TERMINATED</option>
            </Select>
          </Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setHrModal(null)}>Cancel</Button>
            <Button type="submit">Save HR Profile</Button>
          </div>
        </form>
      </Modal>

      <Modal open={salModal !== null} onClose={() => setSalModal(null)} title={`Revise Salary — ${salModal?.fullName ?? ''}`} maxWidth="max-w-md">
        <form onSubmit={submitSalaryRevision} className="space-y-4">
          <Field label="New Salary"><Input type="number" step="0.01" required value={salForm.newSalary} onChange={(e) => setSalForm({ ...salForm, newSalary: e.target.value })} /></Field>
          <Field label="Effective Date"><Input type="date" required value={salForm.effectiveDate} onChange={(e) => setSalForm({ ...salForm, effectiveDate: e.target.value })} /></Field>
          <Field label="Reason"><Input required value={salForm.reason} onChange={(e) => setSalForm({ ...salForm, reason: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setSalModal(null)}>Cancel</Button>
            <Button type="submit">Apply Revision</Button>
          </div>
        </form>
      </Modal>

      <Modal open={offModal !== null} onClose={() => setOffModal(null)} title={`Offboard Employee — ${offModal?.fullName ?? ''}`} maxWidth="max-w-md">
        <form onSubmit={submitOffboard} className="space-y-4">
          <p className="text-sm text-slate-600">Offboarding preserves historical payroll, leave, and review records while disabling linked system sign-in.</p>
          <Field label="Termination Date"><Input type="date" required value={offForm.terminationDate} onChange={(e) => setOffForm({ ...offForm, terminationDate: e.target.value })} /></Field>
          <Field label="Reason"><Input required value={offForm.reason} onChange={(e) => setOffForm({ ...offForm, reason: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setOffModal(null)}>Cancel</Button>
            <Button type="submit" variant="danger">Confirm Offboard</Button>
          </div>
        </form>
      </Modal>

      <Modal open={viewEmp !== null} onClose={() => setViewEmp(null)} title={viewEmp ? `${viewEmp.fullName} (${viewEmp.employeeCode})` : ''}>
        {viewEmp && (
          <div className="space-y-4">
            <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
              {(['overview', 'salary', 'leave', 'onboarding'] as const).map((t) => (
                <Button key={t} size="sm" variant={viewTab === t ? 'primary' : 'secondary'} onClick={() => setViewTab(t)}>
                  {t === 'overview' ? 'Details' : t === 'salary' ? 'Salary History' : t === 'leave' ? 'Leave Balances' : `Onboarding (${viewOnboarding.filter((x) => x.completed).length}/${viewOnboarding.length})`}
                </Button>
              ))}
            </div>
            {viewTab === 'overview' && (
              <dl className="grid gap-3 sm:grid-cols-2 text-sm">
                <div><dt className="text-xs text-slate-500">Department / Job</dt><dd className="font-semibold">{viewEmp.departmentName || '—'} • {viewEmp.jobTitle || '—'}</dd></div>
                <div><dt className="text-xs text-slate-500">Email / Phone</dt><dd className="font-semibold">{viewEmp.email || '—'} • {viewEmp.phone}</dd></div>
                <div><dt className="text-xs text-slate-500">Location</dt><dd className="font-semibold">{viewEmp.city} {viewEmp.address}</dd></div>
                <div><dt className="text-xs text-slate-500">Manager</dt><dd className="font-semibold">{viewEmp.managerName || '—'}</dd></div>
                <div><dt className="text-xs text-slate-500">Bank Account / TIN</dt><dd className="font-semibold">{viewEmp.bankAccount || '—'} • TIN: {viewEmp.tinNumber || '—'}</dd></div>
                <div><dt className="text-xs text-slate-500">Hire / Probation</dt><dd className="font-semibold">{viewEmp.hireDate || '—'} / {viewEmp.probationEndDate || '—'}</dd></div>
                <div><dt className="text-xs text-slate-500">Emergency Contact</dt><dd className="font-semibold">{viewEmp.emergencyContactName || '—'} ({viewEmp.emergencyContactPhone || '—'})</dd></div>
              </dl>
            )}
            {viewTab === 'salary' && (
              <div className="space-y-2 text-sm">
                {viewSalaryHist.length === 0 ? <p className="text-slate-500">No revisions logged.</p> : viewSalaryHist.map((s) => (
                  <div key={s.id} className="flex justify-between rounded-lg border border-slate-100 p-3">
                    <span>{s.effectiveDate} — {s.reason}</span>
                    <span className="font-semibold">{formatMoney(s.previousSalary)} &rarr; {formatMoney(s.newSalary)}</span>
                  </div>
                ))}
              </div>
            )}
            {viewTab === 'leave' && (
              <div className="grid gap-3 sm:grid-cols-2">
                {viewBalances.map((b) => (
                  <div key={b.code} className="rounded-xl border border-slate-200 p-3 text-sm">
                    <div className="flex justify-between font-semibold"><span>{b.displayName}</span><span>{b.remainingDays} days left</span></div>
                    <p className="mt-1 text-xs text-slate-500">Quota {b.annualQuota} • Used {b.usedDays} • Pending {b.pendingDays}</p>
                  </div>
                ))}
              </div>
            )}
            {viewTab === 'onboarding' && (
              <div className="space-y-3 text-sm">
                {canEdit && (
                  <form
                    className="flex gap-2"
                    onSubmit={async (ev) => {
                      ev.preventDefault();
                      if (!newTaskTitle.trim()) return;
                      const created = await api<OnboardingTask>(`/api/employees/${viewEmp.id}/onboarding`, {
                        method: 'POST',
                        body: JSON.stringify({ title: newTaskTitle, category: 'HR', dueDate: null }),
                      });
                      setViewOnboarding((prev) => [...prev, created]);
                      setNewTaskTitle('');
                    }}
                  >
                    <Input placeholder="Add onboarding task..." value={newTaskTitle} onChange={(e) => setNewTaskTitle(e.target.value)} />
                    <Button type="submit" size="sm">Add</Button>
                  </form>
                )}
                {viewOnboarding.length === 0 ? (
                  <p className="text-slate-500">No onboarding tasks assigned.</p>
                ) : (
                  viewOnboarding.map((t) => (
                    <div key={t.id} className="flex items-center justify-between gap-2 rounded-xl border border-slate-100 bg-slate-50 px-3 py-2.5">
                      <button
                        type="button"
                        className="flex items-center gap-2.5 text-left"
                        onClick={async () => {
                          const upd = await api<OnboardingTask>(`/api/onboarding/${t.id}/toggle`, { method: 'PATCH' });
                          setViewOnboarding((prev) => prev.map((x) => (x.id === upd.id ? upd : x)));
                        }}
                      >
                        {t.completed ? <CheckSquare className="h-4 w-4 text-emerald-600" /> : <Square className="h-4 w-4 text-slate-400" />}
                        <span className={t.completed ? 'line-through text-slate-400' : 'font-semibold text-slate-800'}>{t.title}</span>
                      </button>
                      <div className="flex items-center gap-2">
                        <Badge tone="purple">{t.category}</Badge>
                        {canEdit && (
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={async () => {
                              await api(`/api/onboarding/${t.id}`, { method: 'DELETE' });
                              setViewOnboarding((prev) => prev.filter((x) => x.id !== t.id));
                            }}
                          >
                            <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                          </Button>
                        )}
                      </div>
                    </div>
                  ))
                )}
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
