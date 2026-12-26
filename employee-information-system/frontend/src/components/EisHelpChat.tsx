import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Bot, MessageCircle, Send, X } from 'lucide-react';
import type { NavKey, Role } from '@/types/eis';

type ChatMessage = { id: number; from: 'bot' | 'user'; text: string; destination?: NavKey };

const roleNames: Record<Role, string> = {
  STAFF: 'Staff',
  MANAGER: 'Manager',
  HR: 'HR',
  ADMIN: 'Admin',
};

const navLabels: Partial<Record<NavKey, string>> = {
  dashboard: 'Dashboard', profile: 'My Profile', comms: 'Notifications & News',
  employees: 'Employees', departments: 'Departments', 'org-chart': 'Org Chart',
  attendance: 'Attendance & Shifts', leave: 'Leave & Holidays', payroll: 'Payroll & Payslips',
  'reviews-docs': 'Reviews & Documents', 'account-requests': 'Account Requests',
  accounts: 'User Accounts', audit: 'Audit Log', settings: 'System Settings',
};

function replyTo(question: string, role: Role): Omit<ChatMessage, 'id' | 'from'> {
  const q = question.toLowerCase().replace(/[^a-z0-9 ]/g, ' ').replace(/\s+/g, ' ').trim();
  const available = (target: NavKey) => {
    const roles: Record<NavKey, Role[]> = {
      dashboard: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], profile: ['STAFF', 'MANAGER', 'HR', 'ADMIN'],
      comms: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], employees: ['MANAGER', 'HR', 'ADMIN'],
      departments: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], 'org-chart': ['STAFF', 'MANAGER', 'HR', 'ADMIN'],
      attendance: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], leave: ['STAFF', 'MANAGER', 'HR', 'ADMIN'],
      payroll: ['STAFF', 'MANAGER', 'HR', 'ADMIN'], 'reviews-docs': ['STAFF', 'MANAGER', 'HR', 'ADMIN'],
      'account-requests': ['ADMIN'], accounts: ['ADMIN'], audit: ['HR', 'ADMIN'], settings: ['HR', 'ADMIN'],
    };
    return roles[target].includes(role);
  };
  const unavailable = (area: string) => ({
    text: `${area} is available in EIS, but the ${roleNames[role]} role does not have that page. Ask an HR or Admin user if you need access.`,
    destination: undefined,
  });

  if (/^(hi|hello|hey|good morning|good afternoon|good evening)\b/.test(q)) {
    return { text: `Hello! I can explain EIS features and help you find pages available to your ${roleNames[role]} role. What would you like to know?` };
  }
  if (/(what can you do|what can this system do|what does this system do|features|help me|help)$/.test(q)) {
    return { text: `EIS supports employee profiles and workforce management, attendance and shifts, leave requests, payroll and payslips, reviews and documents, notifications, and role-based administration. As ${roleNames[role]}, your available pages are shown in the navigation. Ask about a feature for details.` };
  }
  if (/\b(how many|how much|what is my|what are my|show me my|who is my|look up|find the employee)\b/.test(q)) {
    if (/\b(leave|balance|holiday)\b/.test(q)) return { text: 'I can explain the leave features, but I can’t access or reveal your live leave balance in chat. Open Leave & Holidays to view your own balance and requests.', destination: 'leave' };
    if (/\b(payroll|payslip|salary|earnings|tax)\b/.test(q)) return { text: 'I can explain payroll features, but I can’t access live salary or payslip details in chat. Open Payroll & Payslips to view information available to your account.', destination: 'payroll' };
    if (/\b(attendance|check in|check out|hours)\b/.test(q)) return { text: 'I can explain attendance features, but I can’t look up live attendance records in chat. Open Attendance & Shifts to see the records available to your account.', destination: 'attendance' };
    if (/\b(employee|staff|person|manager)\b/.test(q)) {
      if (!available('employees')) return unavailable('Employee records');
      return { text: 'I can describe employee management, but I can’t look up employee-specific records in chat. Open Employees and use the available directory tools.', destination: 'employees' };
    }
    return { text: 'I can explain what EIS does, but I can’t access live employee-specific records or answer personal account questions in chat. Open the relevant EIS page to view information available to your role.' };
  }
  if (/\b(employee|employees|staff records|workforce|onboard|offboard)\b/.test(q)) {
    if (!available('employees')) return unavailable('Employee management');
    return { text: 'The Employees page lets authorized users manage employee records, assignments, salary history, onboarding checklists, and offboarding. Open it from the Workforce section.', destination: 'employees' };
  }
  if (/\b(department|departments|budget)\b/.test(q)) {
    return { text: 'The Departments page shows department details and budgets. Authorized users can manage department records and review workforce totals.', destination: 'departments' };
  }
  if (/\b(org chart|organization chart|reporting|manager)\b/.test(q)) {
    return { text: 'The Org Chart page displays employee reporting relationships and organizational structure.', destination: 'org-chart' };
  }
  if (/\b(attendance|check in|check out|shift|timesheet|overtime)\b/.test(q)) {
    return { text: 'Attendance & Shifts supports employee check-in and check-out, shift information, attendance history, and authorized attendance corrections.', destination: 'attendance' };
  }
  if (/\b(leave|holiday|vacation|time off|balance)\b/.test(q)) {
    return { text: 'Leave & Holidays lets employees review balances and submit or track leave requests. Managers and HR review requests; HR can manage leave policies and holidays.', destination: 'leave' };
  }
  if (/\b(payroll|payslip|salary|tax|pension|bank export)\b/.test(q)) {
    return { text: 'Payroll & Payslips supports payroll runs, Ethiopian tax and pension calculations, payslip viewing or download, and bank/tax exports. Actions depend on your role and payroll permissions.', destination: 'payroll' };
  }
  if (/\b(review|performance|document|documents|vault)\b/.test(q)) {
    return { text: 'Reviews & Documents supports performance reviews, employee acknowledgments, and employee document records and downloads.', destination: 'reviews-docs' };
  }
  if (/\b(notification|announcement|news)\b/.test(q)) {
    return { text: 'Notifications & News shows your notifications and announcements. HR and Admin users can publish announcements.', destination: 'comms' };
  }
  if (/\b(account request|registration request|approve account|password reset request)\b/.test(q)) {
    if (!available('account-requests')) return unavailable('Account request administration');
    return { text: 'Account Requests lets Admin users review new account requests and password reset requests.', destination: 'account-requests' };
  }
  if (/\b(user account|accounts|users|role)\b/.test(q)) {
    if (!available('accounts')) return unavailable('User account administration');
    return { text: 'User Accounts lets Admin users create or update login accounts, assign roles, and link users to employee records.', destination: 'accounts' };
  }
  if (/\b(audit|activity log)\b/.test(q)) {
    if (!available('audit')) return unavailable('Audit Log');
    return { text: 'The Audit Log lets HR and Admin users review recorded system activity.', destination: 'audit' };
  }
  if (/\b(setting|settings|configure|configuration|tax bracket)\b/.test(q)) {
    if (!available('settings')) return unavailable('System Settings');
    return { text: 'System Settings lets Admin users configure organization and payroll values, reset-code validity, and tax brackets. HR users can view settings and manage tax brackets.', destination: 'settings' };
  }
  if (/\b(profile|my details|personal information)\b/.test(q)) {
    return { text: 'My Profile shows your own employee profile details.', destination: 'profile' };
  }
  if (/\b(dashboard|report|analytics|summary)\b/.test(q)) {
    return { text: 'The Dashboard shows role-scoped workforce and operational summaries, charts, and alerts.', destination: 'dashboard' };
  }
  if (/\b(can you|do you|does eis|does this system|is there|can eis)\b/.test(q)) {
    return { text: 'I can only confirm features documented in this EIS app. It supports HR and workforce tasks such as employee records, attendance, leave, payroll, reviews, documents, and administration. I can’t answer about features outside EIS or provide live employee-specific data.' };
  }
  return { text: 'I can help with EIS features and navigation only. I can’t answer questions outside this system or look up live employee-specific information. Try asking about leave, payroll, attendance, employees, reviews, or your role’s pages.' };
}

export function EisHelpChat({ role, onNavigate }: { role: Role; onNavigate: (page: NavKey) => void }) {
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState('');
  const [messages, setMessages] = useState<ChatMessage[]>([
    { id: 1, from: 'bot', text: `Hi! I’m the EIS guide. I can explain system features and help you find pages available to your ${roleNames[role]} role.` },
  ]);
  const nextId = useRef(2);
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (open) bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages, open]);

  function submit(event: FormEvent) {
    event.preventDefault();
    const question = input.trim();
    if (!question) return;
    const userMessage: ChatMessage = { id: nextId.current++, from: 'user', text: question };
    const answer = replyTo(question, role);
    setMessages((current) => [...current, userMessage, { id: nextId.current++, from: 'bot', ...answer }]);
    setInput('');
  }

  return (
    <div className="no-print fixed bottom-5 right-5 z-40">
      {open && (
        <section aria-label="EIS help chat" className="mb-3 flex h-[min(34rem,calc(100dvh-7rem))] w-[min(23rem,calc(100vw-2rem))] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl shadow-slate-950/20">
          <header className="flex items-center justify-between bg-gradient-to-r from-slate-950 to-indigo-900 px-4 py-3 text-white">
            <div className="flex items-center gap-2.5">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-white/10"><Bot className="h-5 w-5" /></span>
              <div><h2 className="text-sm font-bold">EIS Guide</h2><p className="text-[11px] text-indigo-200">System features and navigation</p></div>
            </div>
            <button type="button" onClick={() => setOpen(false)} aria-label="Close EIS guide" className="rounded-lg p-1.5 text-indigo-100 hover:bg-white/10"><X className="h-4 w-4" /></button>
          </header>
          <div className="flex-1 space-y-3 overflow-y-auto bg-slate-50 p-3.5" aria-live="polite">
            {messages.map((message) => (
              <div key={message.id} className={`max-w-[90%] rounded-2xl px-3.5 py-2.5 text-sm leading-relaxed ${message.from === 'user' ? 'ml-auto rounded-br-md bg-indigo-600 text-white' : 'rounded-bl-md border border-slate-200 bg-white text-slate-700 shadow-sm'}`}>
                <p>{message.text}</p>
                {message.destination && navLabels[message.destination] && (
                  <button type="button" onClick={() => { onNavigate(message.destination!); setOpen(false); }} className="mt-2 text-xs font-bold text-indigo-700 underline decoration-indigo-300 underline-offset-2 hover:text-indigo-900">
                    Open {navLabels[message.destination]} →
                  </button>
                )}
              </div>
            ))}
            <div ref={bottomRef} />
          </div>
          <form onSubmit={submit} className="flex items-center gap-2 border-t border-slate-200 bg-white p-3">
            <input value={input} onChange={(event) => setInput(event.target.value)} aria-label="Ask about EIS" placeholder="Ask about an EIS feature…" className="h-10 min-w-0 flex-1 rounded-xl border border-slate-200 px-3 text-sm outline-none placeholder:text-slate-400 focus:border-indigo-400 focus:ring-2 focus:ring-indigo-100" />
            <button type="submit" disabled={!input.trim()} aria-label="Send question" className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-indigo-600 text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:bg-slate-300"><Send className="h-4 w-4" /></button>
          </form>
        </section>
      )}
      <button type="button" onClick={() => setOpen((value) => !value)} aria-expanded={open} aria-label={open ? 'Close EIS guide' : 'Open EIS guide'} className="ml-auto flex h-14 w-14 items-center justify-center rounded-full bg-gradient-to-br from-blue-600 to-indigo-700 text-white shadow-lg shadow-indigo-950/25 transition hover:scale-105 hover:shadow-xl focus:outline-none focus:ring-4 focus:ring-indigo-200">
        {open ? <X className="h-6 w-6" /> : <MessageCircle className="h-6 w-6" />}
      </button>
    </div>
  );
}
