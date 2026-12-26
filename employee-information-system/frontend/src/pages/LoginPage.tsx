import { useState } from 'react';
import {
  Building2,
  Eye,
  EyeOff,
  KeyRound,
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
import { FaceCapture } from '@/components/FaceCapture';

export function LoginPage({ onSuccess }: { onSuccess: (session: AuthSession) => void }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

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

  const [forgotOpen, setForgotOpen] = useState(false);
  const [forgotTab, setForgotTab] = useState<'request' | 'complete'>('request');
  const [forgotForm, setForgotForm] = useState({ username: '', contactInfo: '', reason: '' });
  const [resetForm, setResetForm] = useState({ username: '', resetCode: '', newPassword: '' });
  const [forgotMsg, setForgotMsg] = useState<string | null>(null);
  const [generatedOtp, setGeneratedOtp] = useState<string | null>(null);
  const [resetFaceDescriptor, setResetFaceDescriptor] = useState<number[] | null>(null);
  const [forgotErr, setForgotErr] = useState<string | null>(null);
  const [forgotBusy, setForgotBusy] = useState(false);

  async function handleLogin(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setSuccess(null);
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

  async function handleForgotRequest(e: React.FormEvent) {
    e.preventDefault();
    setForgotErr(null);
    setForgotMsg(null);
    setGeneratedOtp(null);
    setForgotBusy(true);
    try {
      const res = await api<{ message: string; verificationCode?: string; validityMinutes?: number }>('/api/auth/forgot-password', {
        method: 'POST',
        body: JSON.stringify({ ...forgotForm, faceDescriptor: resetFaceDescriptor }),
      });
      setForgotMsg(`${res.message} Code validity: ${res.validityMinutes ?? 15} minutes.`);
      if (res.verificationCode) {
        setGeneratedOtp(res.verificationCode);
      }
      setResetForm((prev) => ({ ...prev, username: forgotForm.username.trim(), resetCode: '' }));
      setResetFaceDescriptor(null);
      setForgotTab('complete');
    } catch (err) {
      setForgotErr(err instanceof Error ? err.message : 'Request failed');
    } finally {
      setForgotBusy(false);
    }
  }

  async function handleCompleteReset(e: React.FormEvent) {
    e.preventDefault();
    setForgotErr(null);
    setForgotMsg(null);
    setForgotBusy(true);
    try {
      const res = await api<{ message: string }>('/api/auth/reset-password', {
        method: 'POST',
        body: JSON.stringify(resetForm),
      });
      setForgotMsg(res.message);
      setGeneratedOtp(null);
      setUsername(resetForm.username.trim());
      setResetForm({ username: '', resetCode: '', newPassword: '' });
      setForgotTab('request');
      setForgotOpen(false);
      setPassword('');
      setSuccess('Password reset successful. Sign in with your new password.');
    } catch (err) {
      setForgotErr(err instanceof Error ? err.message : 'Password reset failed');
    } finally {
      setForgotBusy(false);
    }
  }

  return (
    <div className="relative flex min-h-screen overflow-hidden bg-slate-100">
      {/* Left Visual Hero */}
      <div className="relative hidden w-[48%] flex-col justify-between overflow-hidden bg-gradient-to-br from-[#080f28] via-[#0f1f4d] to-[#1a1847] p-12 xl:p-14 text-white lg:flex">
        <div className="pointer-events-none absolute -left-24 -top-24 h-80 w-80 rounded-full bg-cyan-500/15 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-24 -right-24 h-96 w-96 rounded-full bg-indigo-500/25 blur-3xl" />

        <div className="relative z-10 flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-cyan-400 via-blue-500 to-indigo-600 shadow-lg shadow-blue-950/50">
            <Building2 className="h-5 w-5 text-white" />
          </div>
          <span className="inline-flex items-center gap-1.5 rounded-full border border-cyan-300/30 bg-cyan-400/10 px-3.5 py-1 text-xs font-bold uppercase tracking-widest text-cyan-200">
            <Sparkles className="h-3.5 w-3.5" />
            EIS v2.0
          </span>
        </div>

        <div className="relative z-10 my-auto max-w-xl space-y-6 py-6">
          <div>
            <h1 className="text-4xl xl:text-5xl font-extrabold leading-[1.12] tracking-tight text-white">
              Employee{' '}
              <span className="bg-gradient-to-r from-cyan-300 via-sky-200 to-indigo-200 bg-clip-text text-transparent">
                Information
              </span>{' '}
              System
            </h1>
            <p className="mt-3 text-base xl:text-lg leading-relaxed text-slate-300">
              Unified workspace for employee records, leave approvals, shifts, and payroll.
            </p>
          </div>

          <div className="overflow-hidden rounded-3xl border border-white/10 bg-[#0d193d]/60 shadow-2xl shadow-slate-950/60">
            <img
              src="/eis-hero.jpg"
              alt="Employee profile and workforce analytics workspace illustration"
              className="w-full h-auto max-h-[360px] object-cover object-center"
            />
          </div>
        </div>

        <div className="relative z-10 flex items-center justify-between border-t border-white/10 pt-5 text-xs font-medium text-slate-300">
          <span className="inline-flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-cyan-300" />
            Verified Role-Based Access
          </span>
          <span className="text-slate-400">STAFF &bull; MANAGER &bull; HR &bull; ADMIN</span>
        </div>
      </div>

      {/* Right Sign-In Area */}
      <div className="bg-subtle-grid relative flex flex-1 items-center justify-center bg-gradient-to-br from-slate-50 via-indigo-50/40 to-blue-50/50 p-6 sm:p-12">
        <div className="pointer-events-none absolute right-12 top-12 h-72 w-72 rounded-full bg-indigo-300/25 blur-3xl" />
        <div className="pointer-events-none absolute bottom-12 left-12 h-72 w-72 rounded-full bg-sky-300/20 blur-3xl" />

        <div className="animate-fade-up relative z-10 w-full max-w-[480px] rounded-3xl border border-slate-200/90 bg-white/95 p-8 sm:p-10 shadow-2xl shadow-indigo-950/10 backdrop-blur">
          <div className="flex items-center gap-4">
            <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-600 via-indigo-600 to-violet-600 text-white shadow-lg shadow-indigo-600/30">
              <Lock className="h-6 w-6" />
            </div>
            <div>
              <span className="text-xs font-bold uppercase tracking-widest text-indigo-600">
                Workforce Portal
              </span>
              <h2 className="text-3xl font-extrabold tracking-tight text-slate-900">Welcome back</h2>
              <p className="mt-0.5 text-sm text-slate-600">Sign in with your approved EIS account</p>
            </div>
          </div>

          <form onSubmit={handleLogin} className="mt-8 space-y-5">
            {success && (
              <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-semibold text-emerald-700">
                {success}
              </div>
            )}
            {error && (
              <div
                role="alert"
                className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-semibold text-rose-700"
              >
                {error}
              </div>
            )}

            <Field label="Username">
              <div className="relative">
                <User className="pointer-events-none absolute left-3.5 top-3.5 h-4 w-4 text-slate-400" />
                <Input
                  required
                  autoFocus
                  placeholder="Enter your username"
                  className="h-11 pl-10 text-[15px]"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                />
              </div>
            </Field>

            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <span className="block text-xs font-bold uppercase tracking-wider text-slate-700">
                  Password
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setForgotErr(null);
                    setForgotMsg(null);
                    setForgotForm((p) => ({ ...p, username: username.trim() || p.username }));
                    setResetForm((p) => ({ ...p, username: username.trim() || p.username }));
                    setForgotOpen(true);
                  }}
                  className="text-xs font-bold text-indigo-600 hover:text-indigo-700 hover:underline"
                >
                  Forgot password?
                </button>
              </div>
              <div className="relative">
                <Lock className="pointer-events-none absolute left-3.5 top-3.5 h-4 w-4 text-slate-400" />
                <Input
                  type={showPwd ? 'text' : 'password'}
                  required
                  placeholder="Enter your password"
                  className="h-11 pl-10 pr-11 text-[15px]"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  onClick={() => setShowPwd((v) => !v)}
                  aria-label={showPwd ? 'Hide password' : 'Show password'}
                  className="absolute right-3 top-3 text-slate-400 transition-colors hover:text-slate-700"
                >
                  {showPwd ? <EyeOff className="h-5 w-5" /> : <Eye className="h-5 w-5" />}
                </button>
              </div>
            </div>

            <Button type="submit" size="lg" className="h-12 w-full text-base font-bold" disabled={loading}>
              {loading ? 'Signing in...' : 'Sign In'}
            </Button>
          </form>

          <div className="mt-7 flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200/80 bg-slate-50 px-4 py-3.5 text-sm">
            <span className="font-medium text-slate-600">New employee without login?</span>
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

      <Modal
        open={forgotOpen}
        onClose={() => setForgotOpen(false)}
        title="Forgot Password Recovery"
        subtitle="Verify your enrolled face first, then use the one-time email code to set a new password."
        maxWidth="max-w-md"
      >
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-1.5 rounded-xl bg-slate-100 p-1">
            <button
              type="button"
              onClick={() => { setForgotTab('request'); setForgotErr(null); }}
              className={`rounded-lg px-3 py-1.5 text-xs font-bold transition-colors ${forgotTab === 'request' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'}`}
            >
              1. Verify Face &amp; Generate Code
            </button>
            <button
              type="button"
              onClick={() => { setForgotTab('complete'); setForgotErr(null); }}
              className={`rounded-lg px-3 py-1.5 text-xs font-bold transition-colors ${forgotTab === 'complete' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'}`}
            >
              2. Reset Password
            </button>
          </div>

          {forgotErr && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{forgotErr}</div>}
          {forgotMsg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{forgotMsg}</div>}
          {generatedOtp && (
            <div className="flex items-center justify-between rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-3">
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-indigo-700">Your Reset Code</p>
                <p className="text-xs text-indigo-600">Enter this code before its expiry time shown above.</p>
              </div>
              <span className="rounded-lg bg-white px-3 py-1.5 font-mono text-xl font-extrabold tracking-widest text-indigo-700 border border-indigo-200 shadow-xs">
                {generatedOtp}
              </span>
            </div>
          )}

          {forgotTab === 'request' ? (
            <form onSubmit={handleForgotRequest} className="space-y-4">
              <Field label="Username">
                <Input
                  required
                  value={forgotForm.username}
                  onChange={(e) => setForgotForm({ ...forgotForm, username: e.target.value })}
                />
              </Field>
              <Field label="Registered Email or Phone" hint="Verified against your employee profile">
                <Input
                  required
                  placeholder="email@company.com or +2519..."
                  value={forgotForm.contactInfo}
                  onChange={(e) => setForgotForm({ ...forgotForm, contactInfo: e.target.value })}
                />
              </Field>
              <FaceCapture
                captured={Boolean(resetFaceDescriptor?.length)}
                onCapture={(descriptor) => setResetFaceDescriptor(descriptor.length === 128 ? descriptor : null)}
              />
              <Field label="Reason (Optional)">
                <Input
                  placeholder="Forgot password / locked out"
                  value={forgotForm.reason}
                  onChange={(e) => setForgotForm({ ...forgotForm, reason: e.target.value })}
                />
              </Field>
              <div className="flex justify-end gap-2 pt-2">
                <Button type="button" variant="secondary" onClick={() => setForgotOpen(false)}>Close</Button>
                <Button type="submit" disabled={forgotBusy || !resetFaceDescriptor?.length}>
                  <KeyRound className="h-4 w-4" />
                  {forgotBusy ? 'Verifying and sending...' : 'Verify Face & Send Code'}
                </Button>
              </div>
            </form>
          ) : (
            <form onSubmit={handleCompleteReset} className="space-y-4">
              <Field label="Username">
                <Input
                  required
                  value={resetForm.username}
                  onChange={(e) => setResetForm({ ...resetForm, username: e.target.value })}
                />
              </Field>
              <Field label="Verification Code" hint="Enter the 8-letter code">
                <Input
                  required
                  className="font-mono tracking-widest"
                  placeholder="e.g. ABCKLMNP"
                  value={resetForm.resetCode}
                  onChange={(e) => setResetForm({ ...resetForm, resetCode: e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, '') })}
                />
              </Field>
              <Field label="New Password" hint="Minimum 8 characters">
                <Input
                  type="password"
                  required
                  minLength={8}
                  value={resetForm.newPassword}
                  onChange={(e) => setResetForm({ ...resetForm, newPassword: e.target.value })}
                />
              </Field>
              <div className="flex justify-end gap-2 pt-2">
                <Button type="button" variant="secondary" onClick={() => setForgotOpen(false)}>Close</Button>
                <Button type="submit" variant="success" disabled={forgotBusy}>
                  {forgotBusy ? 'Updating...' : 'Reset Password'}
                </Button>
              </div>
            </form>
          )}
        </div>
      </Modal>
    </div>
  );
}
