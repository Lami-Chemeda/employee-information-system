import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  Building2,
  CalendarDays,
  CreditCard,
  FileWarning,
  RefreshCw,
  Sparkles,
  UserCheck,
  Users,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { DashboardResponse, DepartmentView } from '@/types/eis';
import { api } from '@/lib/api';
import { formatMoney } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';
import { Select } from '@/components/ui/Input';

export function DashboardPage({ isStaff }: { isStaff: boolean }) {
  const [data, setData] = useState<DashboardResponse | null>(null);
  const [departments, setDepartments] = useState<DepartmentView[]>([]);
  const [deptFilter, setDeptFilter] = useState('All');
  const [error, setError] = useState<string | null>(null);

  async function load(dept = deptFilter) {
    setError(null);
    try {
      const qs = dept && dept !== 'All' ? `?department=${encodeURIComponent(dept)}` : '';
      const [dash, depts] = await Promise.all([
        api<DashboardResponse>(`/api/dashboard${qs}`),
        api<DepartmentView[]>('/api/departments'),
      ]);
      setData(dash);
      setDepartments(depts);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load dashboard');
    }
  }

  useEffect(() => {
    void load(deptFilter);
  }, [deptFilter]);

  if (error) {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
        <span>{error}</span>
        <Button size="sm" variant="secondary" onClick={() => void load()}>
          <RefreshCw className="h-3.5 w-3.5" />
          Retry
        </Button>
      </div>
    );
  }
  if (!data) {
    return <div className="py-12 text-center text-sm text-slate-500">Loading workspace metrics...</div>;
  }

  const kpis = [
    {
      label: isStaff ? 'Profile Status' : 'Total Employees',
      value: isStaff ? (data.activeEmployees > 0 ? 'Active' : 'Inactive') : data.totalEmployees,
      icon: Users,
      accent: 'bg-blue-50 text-blue-600 ring-1 ring-blue-100',
      stripe: 'from-blue-500 to-indigo-500',
    },
    {
      label: 'Active Workforce',
      value: data.activeEmployees,
      icon: UserCheck,
      accent: 'bg-emerald-50 text-emerald-600 ring-1 ring-emerald-100',
      stripe: 'from-emerald-500 to-teal-500',
    },
    {
      label: 'Checked In Today',
      value: data.checkedInTodayCount,
      icon: UserCheck,
      accent: 'bg-cyan-50 text-cyan-600 ring-1 ring-cyan-100',
      stripe: 'from-cyan-500 to-blue-500',
    },
    {
      label: 'On Leave Today',
      value: data.onLeaveTodayCount,
      icon: CalendarDays,
      accent: 'bg-amber-50 text-amber-600 ring-1 ring-amber-100',
      stripe: 'from-amber-400 to-orange-500',
    },
    {
      label: 'Pending Leave Approvals',
      value: data.pendingLeaveCount,
      icon: AlertTriangle,
      accent: 'bg-rose-50 text-rose-600 ring-1 ring-rose-100',
      stripe: 'from-rose-500 to-pink-500',
    },
    {
      label: 'Departments',
      value: data.departmentsCount,
      icon: Building2,
      accent: 'bg-indigo-50 text-indigo-600 ring-1 ring-indigo-100',
      stripe: 'from-indigo-500 to-violet-500',
    },
    {
      label: 'Current Month Payroll',
      value: formatMoney(data.monthlyPayrollTotal, data.currencySymbol),
      icon: CreditCard,
      accent: 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-100',
      stripe: 'from-emerald-600 to-green-500',
    },
    {
      label: 'Expiring Docs (30d)',
      value: data.expiringDocumentsCount,
      icon: FileWarning,
      accent: 'bg-amber-50 text-amber-700 ring-1 ring-amber-100',
      stripe: 'from-amber-500 to-yellow-500',
    },
  ];

  return (
    <div className="space-y-6">
      {/* Hero Banner */}
      <div className="relative overflow-hidden rounded-3xl bg-gradient-to-r from-slate-900 via-blue-950 to-indigo-900 p-6 text-white shadow-lg shadow-blue-950/15 sm:p-7">
        <div className="pointer-events-none absolute -right-12 -top-12 h-52 w-52 rounded-full bg-blue-400/20 blur-2xl" />
        <div className="relative flex flex-wrap items-center justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 rounded-full border border-cyan-300/30 bg-cyan-400/10 px-3 py-1 text-xs font-bold uppercase tracking-wider text-cyan-200">
              <Sparkles className="h-3.5 w-3.5" />
              {data.scopeLabel}
            </span>
            <h3 className="mt-3 text-3xl font-extrabold tracking-tight text-white">
              Workforce &amp;{' '}
              <span className="bg-gradient-to-r from-cyan-300 to-blue-200 bg-clip-text text-transparent">
                Operations Overview
              </span>
            </h3>
            <p className="mt-1.5 text-sm text-slate-200">
              Real-time employee headcount, daily shift attendance, leave pipeline, and payroll totals.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            {!isStaff && (
              <Select
                aria-label="Filter by department"
                className="w-48 border-white/20 bg-white/10 text-white focus:border-blue-300 [&_option]:text-slate-900"
                value={deptFilter}
                onChange={(e) => setDeptFilter(e.target.value)}
              >
                <option value="All">All Departments</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.name}>{d.name}</option>
                ))}
              </Select>
            )}
            <Button
              variant="secondary"
              size="sm"
              className="border-white/20 bg-white/10 text-white hover:bg-white/20 hover:text-white"
              onClick={() => void load()}
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Refresh
            </Button>
          </div>
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {kpis.map((k) => {
          const Icon = k.icon;
          return (
            <Card key={k.label} className="relative overflow-hidden p-5 hover:-translate-y-0.5">
              <div className={`absolute inset-x-0 top-0 h-1 bg-gradient-to-r ${k.stripe}`} />
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">{k.label}</p>
                  <p className="mt-2.5 text-2xl font-extrabold tracking-tight text-slate-900 tabular-nums">{k.value}</p>
                </div>
                <div className={`rounded-xl p-2.5 ${k.accent}`}>
                  <Icon className="h-5 w-5" />
                </div>
              </div>
            </Card>
          );
        })}
      </div>

      {/* Chart + Action Inbox */}
      <div className="grid gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader>
            <div>
              <h4 className="font-bold text-slate-900">
                {isStaff ? 'My Leave Request Breakdown' : 'Active Headcount by Department'}
              </h4>
              <p className="text-xs text-slate-500">Live distribution from backend analytics</p>
            </div>
          </CardHeader>
          <CardContent className="h-80">
            {data.chartData.length === 0 ? (
              <div className="flex h-full items-center justify-center text-sm text-slate-400">
                No chart metrics available yet.
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.chartData} margin={{ top: 10, right: 16, left: -12, bottom: 8 }}>
                  <defs>
                    <linearGradient id="eisBarGradient" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor="#4f46e5" />
                      <stop offset="100%" stopColor="#2563eb" />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
                  <XAxis dataKey="name" tick={{ fontSize: 12, fill: '#475569' }} axisLine={false} tickLine={false} />
                  <YAxis allowDecimals={false} tick={{ fontSize: 12, fill: '#475569' }} axisLine={false} tickLine={false} />
                  <Tooltip
                    cursor={{ fill: 'rgba(99, 102, 241, 0.08)' }}
                    contentStyle={{
                      borderRadius: '12px',
                      border: '1px solid #e2e8f0',
                      boxShadow: '0 10px 25px -5px rgba(15, 23, 42, 0.1)',
                    }}
                  />
                  <Bar dataKey="value" fill="url(#eisBarGradient)" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div>
              <h4 className="font-bold text-slate-900">Action Inbox</h4>
              <p className="text-xs text-slate-500">Live compliance &amp; workflow alerts</p>
            </div>
            <Badge status={data.unreadNotificationsCount > 0 ? 'PENDING' : 'INFO'}>
              {data.unreadNotificationsCount} unread
            </Badge>
          </CardHeader>
          <CardContent className="space-y-3">
            {data.alerts.length === 0 ? (
              <p className="text-sm text-slate-500">No urgent action items.</p>
            ) : (
              data.alerts.map((a, idx) => (
                <div
                  key={idx}
                  className="rounded-xl border border-slate-100 border-l-4 border-l-indigo-500 bg-slate-50/90 p-3.5 transition-colors hover:bg-white"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-bold text-slate-900">{a.title}</span>
                    <Badge status={a.severity} />
                  </div>
                  <p className="mt-1 text-xs text-slate-600">{a.detail}</p>
                </div>
              ))
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
