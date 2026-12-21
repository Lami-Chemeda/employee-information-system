import { useEffect, useState } from 'react';
import {
  Briefcase,
  Building2,
  CheckSquare,
  CreditCard,
  Mail,
  MapPin,
  Phone,
  Shield,
  Square,
  TrendingUp,
  UserCheck,
} from 'lucide-react';
import type { AuthSession, EmployeeView, OnboardingTask } from '@/types/eis';
import { api } from '@/lib/api';
import { formatMoney } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';

interface SalaryHistoryItem {
  id: number;
  previousSalary: number;
  newSalary: number;
  effectiveDate: string;
  reason: string;
  changedBy: string;
}

export function ProfilePage({ session }: { session: AuthSession }) {
  const [emp, setEmp] = useState<EmployeeView | null>(null);
  const [history, setHistory] = useState<SalaryHistoryItem[]>([]);
  const [tasks, setTasks] = useState<OnboardingTask[]>([]);
  const [err, setErr] = useState<string | null>(null);

  useEffect(() => {
    if (!session.employeeId) return;
    Promise.all([
      api<EmployeeView>(`/api/employees/${session.employeeId}`),
      api<SalaryHistoryItem[]>(`/api/employees/${session.employeeId}/salary-history`),
      api<OnboardingTask[]>(`/api/employees/${session.employeeId}/onboarding`),
    ])
      .then(([e, h, t]) => {
        setEmp(e);
        setHistory(h);
        setTasks(t);
      })
      .catch((e) => setErr(e instanceof Error ? e.message : 'Unable to load profile'));
  }, [session.employeeId]);

  async function toggleTask(taskId: number) {
    const updated = await api<OnboardingTask>(`/api/onboarding/${taskId}/toggle`, { method: 'PATCH' });
    setTasks((prev) => prev.map((t) => (t.id === updated.id ? updated : t)));
  }

  if (!session.employeeId) {
    return (
      <Card className="overflow-hidden">
        <div className="h-28 bg-gradient-to-r from-slate-900 via-blue-950 to-indigo-900" />
        <CardContent className="-mt-12 space-y-4">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div className="flex items-end gap-4">
              <div className="flex h-20 w-20 items-center justify-center rounded-2xl border-4 border-white bg-gradient-to-br from-blue-600 to-indigo-600 text-2xl font-extrabold uppercase text-white shadow-lg">
                {session.username.slice(0, 2)}
              </div>
              <div className="pb-1">
                <h3 className="text-xl font-extrabold text-slate-900">{session.username}</h3>
                <p className="text-sm text-slate-500">System Administrator Operator</p>
              </div>
            </div>
            <Badge status={session.role} />
          </div>
          <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-600">
            This system-level account manages platform approvals, policies, and audit trails without being tied to an employee personnel file.
          </div>
        </CardContent>
      </Card>
    );
  }

  if (err) {
    return <div className="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">{err}</div>;
  }
  if (!emp) {
    return <div className="py-12 text-center text-sm text-slate-500">Loading your profile...</div>;
  }

  const initials = `${emp.firstName.charAt(0)}${emp.lastName.charAt(0)}`.toUpperCase();

  const detailItems = [
    { icon: Mail, label: 'Work Email', value: emp.email || '—' },
    { icon: Phone, label: 'Phone Number', value: emp.phone },
    { icon: MapPin, label: 'Location', value: [emp.city, emp.address].filter(Boolean).join(', ') },
    { icon: Building2, label: 'Department', value: emp.departmentName || 'Unassigned' },
    { icon: Briefcase, label: 'Job Title', value: emp.jobTitle || '—' },
    { icon: UserCheck, label: 'Reporting Manager', value: emp.managerName || '—' },
    { icon: Shield, label: 'Contract & Hire Date', value: `${emp.contractType} • ${emp.hireDate || '—'}` },
    { icon: CreditCard, label: 'Bank Account / TIN', value: `${emp.bankAccount || '—'} • TIN: ${emp.tinNumber || '—'}` },
    { icon: Phone, label: 'Emergency Contact', value: [emp.emergencyContactName, emp.emergencyContactPhone].filter(Boolean).join(' • ') || '—' },
  ];

  return (
    <div className="space-y-6">
      <Card className="overflow-hidden">
        <div className="relative h-32 bg-gradient-to-r from-slate-900 via-blue-950 to-indigo-900">
          <div className="pointer-events-none absolute -right-10 -top-10 h-44 w-44 rounded-full bg-blue-400/20 blur-2xl" />
        </div>
        <CardContent className="-mt-12 space-y-6">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div className="flex items-end gap-4">
              <div className="flex h-24 w-24 items-center justify-center rounded-2xl border-4 border-white bg-gradient-to-br from-blue-600 to-indigo-600 text-2xl font-extrabold text-white shadow-lg">
                {initials}
              </div>
              <div className="pb-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h3 className="text-2xl font-extrabold tracking-tight text-slate-900">{emp.fullName}</h3>
                  <Badge status={emp.employmentStatus} />
                </div>
                <p className="mt-0.5 text-sm font-medium text-slate-500">
                  {emp.employeeCode} &bull; {emp.jobTitle || 'Staff Member'} &bull; {emp.departmentName || 'General'}
                </p>
              </div>
            </div>
            <div className="rounded-2xl border border-emerald-200 bg-emerald-50/70 px-4 py-2.5 text-right">
              <p className="text-[11px] font-bold uppercase tracking-wider text-emerald-700">Monthly Base Salary</p>
              <p className="text-lg font-extrabold text-emerald-900 tabular-nums">{formatMoney(emp.salary)}</p>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {detailItems.map((item) => {
              const Icon = item.icon;
              return (
                <div key={item.label} className="rounded-xl border border-slate-100 bg-slate-50/90 p-3.5">
                  <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-500">
                    <Icon className="h-3.5 w-3.5 text-indigo-500" />
                    {item.label}
                  </div>
                  <p className="mt-1.5 text-sm font-semibold text-slate-900 break-words">{item.value}</p>
                </div>
              );
            })}
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2.5">
            <div className="rounded-xl bg-emerald-50 p-2 text-emerald-600">
              <TrendingUp className="h-4 w-4" />
            </div>
            <div>
              <h4 className="font-bold text-slate-900">Compensation &amp; Salary History</h4>
              <p className="text-xs text-slate-500">Chronological salary adjustments recorded by HR</p>
            </div>
          </div>
          <CreditCard className="h-4 w-4 text-slate-400" />
        </CardHeader>
        <CardContent>
          {history.length === 0 ? (
            <p className="text-sm text-slate-500">No salary revisions recorded yet.</p>
          ) : (
            <div className="space-y-2.5">
              {history.map((h) => (
                <div key={h.id} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-100 bg-slate-50/80 px-4 py-3 text-sm">
                  <div>
                    <p className="font-semibold text-slate-900">{h.reason}</p>
                    <p className="text-xs text-slate-500">Effective {h.effectiveDate} &bull; Updated by {h.changedBy}</p>
                  </div>
                  <div className="flex items-center gap-2 font-bold tabular-nums">
                    <span className="text-slate-400 line-through">{formatMoney(h.previousSalary)}</span>
                    <span className="text-slate-400">&rarr;</span>
                    <span className="rounded-lg bg-emerald-50 px-2.5 py-1 text-emerald-700">{formatMoney(h.newSalary)}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2.5">
            <div className="rounded-xl bg-indigo-50 p-2 text-indigo-600">
              <CheckSquare className="h-4 w-4" />
            </div>
            <div>
              <h4 className="font-bold text-slate-900">Onboarding Checklist</h4>
              <p className="text-xs text-slate-500">Track and check off your HR, Payroll, and IT setup tasks</p>
            </div>
          </div>
          <Badge tone="blue">{tasks.filter((t) => t.completed).length} / {tasks.length} done</Badge>
        </CardHeader>
        <CardContent className="space-y-2">
          {tasks.length === 0 ? (
            <p className="text-sm text-slate-500">No onboarding tasks assigned.</p>
          ) : (
            tasks.map((t) => (
              <button
                key={t.id}
                type="button"
                onClick={() => void toggleTask(t.id)}
                className="flex w-full items-center justify-between gap-3 rounded-xl border border-slate-100 bg-slate-50/80 px-4 py-3 text-left text-sm transition-colors hover:bg-indigo-50/40"
              >
                <span className="flex items-center gap-3">
                  {t.completed ? (
                    <CheckSquare className="h-4 w-4 text-emerald-600 shrink-0" />
                  ) : (
                    <Square className="h-4 w-4 text-slate-400 shrink-0" />
                  )}
                  <span className={t.completed ? 'line-through text-slate-400' : 'font-semibold text-slate-900'}>
                    {t.title}
                  </span>
                </span>
                <Badge tone="purple">{t.category}</Badge>
              </button>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
}
