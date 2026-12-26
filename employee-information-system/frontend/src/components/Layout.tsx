import { useState, type ReactNode } from 'react';
import {
  Activity,
  Bell,
  Building2,
  CalendarClock,
  CalendarDays,
  CreditCard,
  ExternalLink,
  FileCheck2,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Menu,
  Network,
  Settings,
  ShieldCheck,
  UserCheck,
  UserCircle2,
  Users,
  X,
} from 'lucide-react';
import type { AuthSession, NavKey, Role } from '@/types/eis';
import { cn } from '@/lib/utils';
import { Badge } from './ui/Badge';
import { Button } from './ui/Button';
import { Field, Input } from './ui/Input';
import { Modal } from './ui/Modal';
import { api } from '@/lib/api';
import { EisHelpChat } from './EisHelpChat';

interface NavItem {
  key: NavKey;
  label: string;
  icon: typeof LayoutDashboard;
  roles: Role[];
  group: 'Workspace' | 'Workforce' | 'Operations' | 'Governance';
}

const NAV_ITEMS: NavItem[] = [
  { key: 'dashboard', label: 'Dashboard', icon: LayoutDashboard, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Workspace' },
  { key: 'profile', label: 'My Profile', icon: UserCircle2, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Workspace' },
  { key: 'comms', label: 'Notifications & News', icon: Bell, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Workspace' },

  { key: 'employees', label: 'Employees', icon: Users, roles: ['MANAGER', 'HR', 'ADMIN'], group: 'Workforce' },
  { key: 'departments', label: 'Departments', icon: Building2, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Workforce' },
  { key: 'org-chart', label: 'Org Chart', icon: Network, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Workforce' },

  { key: 'attendance', label: 'Attendance & Shifts', icon: CalendarClock, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Operations' },
  { key: 'leave', label: 'Leave & Holidays', icon: CalendarDays, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Operations' },
  { key: 'payroll', label: 'Payroll & Payslips', icon: CreditCard, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Operations' },
  { key: 'reviews-docs', label: 'Reviews & Documents', icon: FileCheck2, roles: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], group: 'Operations' },

  { key: 'account-requests', label: 'Account Requests', icon: UserCheck, roles: ['ADMIN'], group: 'Governance' },
  { key: 'accounts', label: 'User Accounts', icon: ShieldCheck, roles: ['ADMIN'], group: 'Governance' },
  { key: 'audit', label: 'Audit Log', icon: Activity, roles: ['HR', 'ADMIN'], group: 'Governance' },
  { key: 'settings', label: 'System Settings', icon: Settings, roles: ['ADMIN', 'HR'], group: 'Governance' },
];

export function Layout({
  session,
  activeNav,
  onSelectNav,
  unreadCount,
  pendingReqCount,
  onLogout,
  children,
}: {
  session: AuthSession;
  activeNav: NavKey;
  onSelectNav: (nav: NavKey) => void;
  unreadCount: number;
  pendingReqCount: number;
  onLogout: () => void;
  children: ReactNode;
}) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [pwdOpen, setPwdOpen] = useState(session.mustChangePassword);
  const [curPwd, setCurPwd] = useState('');
  const [newPwd, setNewPwd] = useState('');
  const [pwdMsg, setPwdMsg] = useState<string | null>(null);
  const [pwdErr, setPwdErr] = useState<string | null>(null);

  const visibleItems = NAV_ITEMS.filter((i) => i.roles.includes(session.role));
  const groups = ['Workspace', 'Workforce', 'Operations', 'Governance'] as const;
  const activeItem = NAV_ITEMS.find((i) => i.key === activeNav);

  async function submitPasswordChange(e: React.FormEvent) {
    e.preventDefault();
    setPwdErr(null);
    setPwdMsg(null);
    try {
      await api('/api/auth/change-password', {
        method: 'POST',
        body: JSON.stringify({ currentPassword: curPwd, newPassword: newPwd }),
      });
      setPwdMsg('Password changed successfully.');
      setCurPwd('');
      setNewPwd('');
      setTimeout(() => setPwdOpen(false), 900);
    } catch (err) {
      setPwdErr(err instanceof Error ? err.message : 'Failed to change password');
    }
  }

  const sidebarContent = (
    <div className="flex h-full flex-col bg-gradient-to-b from-slate-950 via-[#0f1c3f] to-[#172554] text-slate-100 shadow-xl">
      <div className="flex items-center justify-between border-b border-white/10 px-5 py-5">
        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-blue-500 to-indigo-500 shadow-md shadow-blue-950/50">
            <Building2 className="h-5 w-5 text-white" />
          </div>
          <div>
            <p className="text-[10px] font-bold uppercase tracking-widest text-blue-300">EIS v2.0</p>
            <h1 className="text-sm font-extrabold tracking-tight text-white">People &amp; HR Suite</h1>
          </div>
        </div>
        <button
          type="button"
          className="rounded-lg p-1 text-slate-300 hover:bg-white/10 lg:hidden"
          onClick={() => setMobileOpen(false)}
          aria-label="Close navigation"
        >
          <X className="h-5 w-5" />
        </button>
      </div>

      <nav className="flex-1 space-y-5 overflow-y-auto px-3 py-4">
        {groups.map((group) => {
          const items = visibleItems.filter((i) => i.group === group);
          if (items.length === 0) return null;
          return (
            <div key={group}>
              <p className="mb-1.5 px-3 text-[10px] font-bold uppercase tracking-widest text-slate-400">
                {group}
              </p>
              <div className="space-y-1">
                {items.map((item) => {
                  const Icon = item.icon;
                  const active = activeNav === item.key;
                  const badgeCount =
                    item.key === 'comms'
                      ? unreadCount
                      : item.key === 'account-requests'
                        ? pendingReqCount
                        : 0;
                  return (
                    <button
                      key={item.key}
                      type="button"
                      onClick={() => {
                        onSelectNav(item.key);
                        setMobileOpen(false);
                      }}
                      className={cn(
                        'group flex w-full items-center justify-between rounded-xl px-3 py-2.5 text-left text-sm font-medium transition-all',
                        active
                          ? 'bg-gradient-to-r from-blue-600 to-indigo-600 text-white shadow-md shadow-blue-950/50'
                          : 'text-slate-300 hover:bg-white/10 hover:text-white',
                      )}
                    >
                      <span className="flex items-center gap-2.5">
                        <Icon className={cn('h-4 w-4 shrink-0', active ? 'text-white' : 'text-slate-400 group-hover:text-blue-300')} />
                        <span>{item.label}</span>
                      </span>
                      {badgeCount > 0 && (
                        <span className="rounded-full bg-amber-400 px-2 py-0.5 text-[11px] font-extrabold text-slate-950 shadow-xs">
                          {badgeCount}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </div>
          );
        })}
      </nav>

      <div className="border-t border-white/10 p-4 space-y-3 bg-slate-950/30">
        <div className="flex items-center justify-between gap-2 rounded-xl border border-white/10 bg-white/5 px-3 py-2.5">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-blue-500 to-indigo-600 text-xs font-extrabold uppercase text-white">
              {session.username.slice(0, 2)}
            </div>
            <div className="min-w-0">
              <p className="truncate text-sm font-bold text-white">{session.username}</p>
              <p className="text-[11px] text-slate-400">
                {session.employeeId ? `Employee #${session.employeeId}` : 'Administrator'}
              </p>
            </div>
          </div>
          <Badge status={session.role} />
        </div>
        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => setPwdOpen(true)}
            className="flex items-center justify-center gap-1.5 rounded-xl border border-white/15 bg-white/5 px-2.5 py-2 text-xs font-semibold text-slate-200 transition-colors hover:bg-white/10"
          >
            <KeyRound className="h-3.5 w-3.5" />
            Password
          </button>
          <button
            type="button"
            onClick={onLogout}
            className="flex items-center justify-center gap-1.5 rounded-xl border border-rose-400/30 bg-rose-500/15 px-2.5 py-2 text-xs font-semibold text-rose-200 transition-colors hover:bg-rose-500/25"
          >
            <LogOut className="h-3.5 w-3.5" />
            Sign Out
          </button>
        </div>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen">
      <aside className="no-print hidden shrink-0 lg:block" style={{ width: '17.25rem' }}>
        <div className="sticky top-0 h-screen">{sidebarContent}</div>
      </aside>

      {mobileOpen && (
        <div className="no-print fixed inset-0 z-40 flex lg:hidden">
          <div className="w-72 shrink-0">{sidebarContent}</div>
          <div className="flex-1 bg-slate-950/60 backdrop-blur-xs" onClick={() => setMobileOpen(false)} />
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="no-print sticky top-0 z-30 flex items-center justify-between border-b border-slate-200/80 bg-white/85 px-6 py-3.5 backdrop-blur-md">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation"
              className="rounded-xl border border-slate-200 p-2 text-slate-600 hover:bg-slate-50 lg:hidden"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div>
              <div className="flex items-center gap-2">
                <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-[11px] font-bold uppercase tracking-wider text-indigo-700">
                  {activeItem?.group ?? 'Workspace'}
                </span>
                <span className="text-slate-300">/</span>
                <h2 className="text-xl font-extrabold tracking-tight text-slate-900">
                  {activeItem?.label ?? 'Dashboard'}
                </h2>
              </div>
              <p className="mt-0.5 text-xs font-medium text-slate-500">Enterprise Workforce &amp; HR Management Portal</p>
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            <a
              href="/swagger-ui.html"
              target="_blank"
              rel="noreferrer"
              className="hidden items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-600 transition-colors hover:border-indigo-200 hover:bg-indigo-50/50 hover:text-indigo-700 sm:inline-flex"
            >
              API Docs
              <ExternalLink className="h-3 w-3" />
            </a>
            <button
              type="button"
              onClick={() => onSelectNav('comms')}
              className="relative rounded-xl border border-slate-200 bg-white p-2 text-slate-600 transition-colors hover:bg-slate-50"
              aria-label="Notifications"
            >
              <Bell className="h-4 w-4" />
              {unreadCount > 0 && (
                <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-gradient-to-r from-blue-600 to-indigo-600 px-1 text-[10px] font-bold text-white shadow-sm">
                  {unreadCount}
                </span>
              )}
            </button>
          </div>
        </header>

        <main className="animate-fade-up flex-1 p-5 sm:p-6 lg:p-8">{children}</main>
      </div>

      <Modal open={pwdOpen} onClose={() => setPwdOpen(false)} title="Change Password" maxWidth="max-w-md">
        <form onSubmit={submitPasswordChange} className="space-y-4">
          {session.mustChangePassword && (
            <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">
              Your account requires a password update before continuing normal operations.
            </div>
          )}
          {pwdErr && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{pwdErr}</div>}
          {pwdMsg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{pwdMsg}</div>}
          <Field label="Current Password">
            <Input type="password" required value={curPwd} onChange={(e) => setCurPwd(e.target.value)} />
          </Field>
          <Field label="New Password" hint="Minimum 8 characters">
            <Input type="password" required minLength={8} value={newPwd} onChange={(e) => setNewPwd(e.target.value)} />
          </Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setPwdOpen(false)}>Cancel</Button>
            <Button type="submit">Update Password</Button>
          </div>
        </form>
      </Modal>
      <EisHelpChat role={session.role} onNavigate={onSelectNav} />
    </div>
  );
}
