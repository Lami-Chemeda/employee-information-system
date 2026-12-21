import { useState } from 'react';
import {
  Building2,
  CheckCircle2,
  Eye,
  EyeOff,
  Lock,
  ShieldCheck,
  Sparkles,
  User,
  UserPlus,
} from 'lucide-react';
import type { AuthSession } from '@/types/eis';
import { api, saveSession } from '@/lib/api';
import { Button } from '@/components/ui/Button';
import { Field, Input, Select } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';

export function LoginPage({ onSuccess }: { onSuccess: (session: AuthSession) => void }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [regOpen, setRegOpen] = useState(false);
  const [regForm, setRegForm] = useState({
    username: '',
    employeeCode: '',
    fullName: '',
    email: '',
    phone: '',
    requestedRole: 'STAFF',
    password: '',
  });
  const [regMsg, setRegMsg] = useState<string | null>(null);
  const [regErr, setRegErr] = useState<string | null>(null);
  const [regBusy, setRegBusy] = useState(false);

  async function handleLogin(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const session = await api<AuthSession>('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username: username.trim(), password }),
      });
      saveSession(session);
      onSuccess(session);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Sign in failed');
    } finally {
      setLoading(false);
    }
  }

  async function handleRegister(e: React.FormEvent) {
    e.preventDefault();
    setRegErr(null);
    setRegMsg(null);
    setRegBusy(true);
    try {
      const res = await api<{ message: string }>('/api/auth/register', {
        method: 'POST',
        body: JSON.stringify(regForm),
      });
      setRegMsg(res.message);
      setRegForm({
        username: '',
        employeeCode: '',
        fullName: '',
        email: '',
        phone: '',
        requestedRole: 'STAFF',
        password: '',
      });
    } catch (err) {
      setRegErr(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setRegBusy(false);
    }
  }

  return (
    <div className="relative flex min-h-screen overflow-hidden bg-slate-100">
      {/* Left Hero Panel */}
      <div className="relative hidden w-[46%] flex-col justify-between overflow-hidden bg-gradient-to-br from-slate-950 via-blue-950 to-indigo-900 p-12 text-white lg:flex">
        {/* Ambient decorative glow */}
        <div className="pointer-events-none absolute -left-24 -top-24 h-80 w-80 rounded-full bg-blue-500/20 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-24 -right-24 h-96 w-96 rounded-full bg-indigo-500/25 blur-3xl" />

        <div className="relative z-10">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-blue-500 to-indigo-500 shadow-lg shadow-blue-900/40">
              <Building2 className="h-5 w-5 text-white" />
            </div>
            <span className="inline-flex items-center gap-1.5 rounded-full border border-blue-400/30 bg-blue-500/15 px-3 py-1 text-xs font-bold uppercase tracking-wider text-blue-200">
              <Sparkles className="h-3.5 w-3.5" />
              EIS v2.0 Enterprise
            </span>
          </div>

          <h1 className="mt-8 text-4xl font-extrabold leading-tight tracking-tight text-white">
            Employee Information System
          </h1>
          <p className="mt-4 max-w-md text-base leading-relaxed text-slate-300">
            Unified people operations hub for employee profiles, organizational departments,
            two-stage leave workflows, shift tracking, Ethiopian payroll, and audit governance.
          </p>

          <div className="mt-9 grid gap-3">
            {[
              {
                title: 'Role-Based Access Control',
                desc: 'Dedicated permissions for STAFF, MANAGER, HR, and ADMIN actors',
              },
              {
                title: 'Ethiopian Payroll & Tax Engine',
                desc: 'Progressive income tax brackets, overtime, and 7%/11% pension splits',
              },
              {
                title: 'Admin-Verified Self-Registration',
                desc: 'New employees request accounts and unlock login upon admin approval',
              },
            ].map((item) => (
              <div
                key={item.title}
                className="flex items-start gap-3.5 rounded-2xl border border-white/10 bg-white/5 p-4 backdrop-blur-md transition-colors hover:bg-white/10"
              >
                <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-emerald-400" />
                <div>
                  <p className="text-sm font-bold text-white">{item.title}</p>
                  <p className="mt-0.5 text-xs text-slate-300">{item.desc}</p>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="relative z-10 flex items-center justify-between border-t border-white/10 pt-5 text-xs text-slate-300">
          <span className="inline-flex items-center gap-1.5">
            <ShieldCheck className="h-4 w-4 text-blue-300" />
            JWT Secured REST API
          </span>
          <span>Spring Boot 3 &bull; React &bull; MySQL</span>
        </div>
      </div>

      {/* Right Sign-In Form */}
      <div className="relative flex flex-1 items-center justify-center p-6 sm:p-12">
        <div className="pointer-events-none absolute right-10 top-10 h-64 w-64 rounded-full bg-indigo-200/40 blur-3xl" />

        <div className="animate-fade-up relative z-10 w-full max-w-md rounded-3xl border border-slate-200/90 bg-white/95 p-8 shadow-2xl shadow-slate-300/40 backdrop-blur">
          <div className="flex items-center gap-3.5">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-600 text-white shadow-lg shadow-blue-600/25">
              <Lock className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-2xl font-extrabold tracking-tight text-slate-900">Welcome back</h2>
              <p className="text-sm text-slate-500">Sign in with your approved EIS account</p>
            </div>
          </div>

          <form onSubmit={handleLogin} className="mt-7 space-y-5">
            {error && (
              <div
                role="alert"
                className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-700"
              >
                {error}
              </div>
            )}

            <Field label="Username">
              <div className="relative">
                <User className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <Input
                  required
                  autoFocus
                  placeholder="Enter your username"
                  className="pl-9"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                />
              </div>
            </Field>

            <Field label="Password">
              <div className="relative">
                <Lock className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <Input
                  type={showPwd ? 'text' : 'password'}
                  required
                  placeholder="Enter your password"
                  className="pl-9 pr-10"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  onClick={() => setShowPwd((v) => !v)}
                  aria-label={showPwd ? 'Hide password' : 'Show password'}
                  className="absolute right-2.5 top-2.5 text-slate-400 transition-colors hover:text-slate-700"
                >
                  {showPwd ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </Field>

            <Button type="submit" size="lg" className="w-full" disabled={loading}>
              {loading ? 'Signing in...' : 'Sign In'}
            </Button>
          </form>

          <div className="mt-6 flex items-center justify-between rounded-2xl border border-slate-100 bg-slate-50/90 px-4 py-3 text-sm">
            <span className="text-slate-600">New employee without login?</span>
            <Button type="button" variant="secondary" size="sm" onClick={() => setRegOpen(true)}>
              <UserPlus className="h-4 w-4 text-indigo-600" />
              Create Account
            </Button>
          </div>
        </div>
      </div>

      <Modal
        open={regOpen}
        onClose={() => setRegOpen(false)}
        title="Create Account Request"
        subtitle="Your account will become active after an administrator verifies and approves your request."
        maxWidth="max-w-lg"
      >
        <form onSubmit={handleRegister} className="space-y-4">
          {regErr && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{regErr}</div>}
          {regMsg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{regMsg}</div>}
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Username" hint="3-23 chars (letters, numbers, . _ -)">
              <Input
                required
                value={regForm.username}
                onChange={(e) => setRegForm({ ...regForm, username: e.target.value })}
              />
            </Field>
            <Field label="Employee Code" hint="Optional (e.g. EMP-0001)">
              <Input
                value={regForm.employeeCode}
                onChange={(e) => setRegForm({ ...regForm, employeeCode: e.target.value })}
              />
            </Field>
          </div>
          <Field label="Full Name">
            <Input
              required
              value={regForm.fullName}
              onChange={(e) => setRegForm({ ...regForm, fullName: e.target.value })}
            />
          </Field>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Email">
              <Input
                type="email"
                required
                value={regForm.email}
                onChange={(e) => setRegForm({ ...regForm, email: e.target.value })}
              />
            </Field>
            <Field label="Phone">
              <Input
                required
                placeholder="+2519..."
                value={regForm.phone}
                onChange={(e) => setRegForm({ ...regForm, phone: e.target.value })}
              />
            </Field>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Requested Role">
              <Select
                value={regForm.requestedRole}
                onChange={(e) => setRegForm({ ...regForm, requestedRole: e.target.value })}
              >
                <option value="STAFF">STAFF</option>
                <option value="MANAGER">MANAGER</option>
                <option value="HR">HR</option>
              </Select>
            </Field>
            <Field label="Password" hint="Minimum 8 characters">
              <Input
                type="password"
                required
                minLength={8}
                value={regForm.password}
                onChange={(e) => setRegForm({ ...regForm, password: e.target.value })}
              />
            </Field>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setRegOpen(false)}>Close</Button>
            <Button type="submit" disabled={regBusy}>{regBusy ? 'Submitting...' : 'Submit for Approval'}</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
