import { useCallback, useEffect, useState } from 'react';
import type { AccountRequestRow, AuthSession, NavKey, NotificationRow, PasswordResetRequestRow } from './types/eis';
import { api, getStoredSession, saveSession } from './lib/api';
import { Layout } from './components/Layout';
import { LoginPage } from './pages/LoginPage';
import { DashboardPage } from './pages/DashboardPage';
import { ProfilePage } from './pages/ProfilePage';
import { EmployeesPage } from './pages/EmployeesPage';
import { DepartmentsPage } from './pages/DepartmentsPage';
import { OrgChartPage } from './pages/OrgChartPage';
import { AttendancePage } from './pages/AttendancePage';
import { LeavePage } from './pages/LeavePage';
import { PayrollPage } from './pages/PayrollPage';
import { ReviewsDocsPage } from './pages/ReviewsDocsPage';
import { CommsPage } from './pages/CommsPage';
import { AccountRequestsPage, AccountsPage, AuditLogPage, SettingsPage } from './pages/AdminPages';

export default function App() {
  const [session, setSession] = useState<AuthSession | null>(() => getStoredSession());
  const [activeNav, setActiveNav] = useState<NavKey>('dashboard');
  const [unreadCount, setUnreadCount] = useState(0);
  const [pendingReqCount, setPendingReqCount] = useState(0);

  const refreshBadges = useCallback(async (cur: AuthSession | null) => {
    if (!cur) return;
    try {
      const notifs = await api<NotificationRow[]>('/api/notifications?unreadOnly=true');
      setUnreadCount(notifs.length);
      if (cur.role === 'ADMIN') {
        const [reqs, resets] = await Promise.all([
          api<AccountRequestRow[]>('/api/admin/account-requests?status=PENDING'),
          api<PasswordResetRequestRow[]>('/api/admin/password-resets?status=PENDING'),
        ]);
        setPendingReqCount(reqs.length + resets.length);
      } else {
        setPendingReqCount(0);
      }
    } catch {
      // Badge sync failures shouldn't interrupt navigation
    }
  }, []);

  useEffect(() => {
    const onUnauthorized = () => {
      setSession(null);
      setActiveNav('dashboard');
    };
    window.addEventListener('eis:unauthorized', onUnauthorized);
    return () => window.removeEventListener('eis:unauthorized', onUnauthorized);
  }, []);

  useEffect(() => {
    void refreshBadges(session);
  }, [session, refreshBadges]);

  function handleLogout() {
    saveSession(null);
    setSession(null);
    setActiveNav('dashboard');
  }

  if (!session) {
    return (
      <LoginPage
        onSuccess={(s) => {
          setSession(s);
          setActiveNav('dashboard');
        }}
      />
    );
  }

  return (
    <Layout
      session={session}
      activeNav={activeNav}
      onSelectNav={setActiveNav}
      unreadCount={unreadCount}
      pendingReqCount={pendingReqCount}
      onLogout={handleLogout}
    >
      {activeNav === 'dashboard' && <DashboardPage isStaff={session.role === 'STAFF'} />}
      {activeNav === 'profile' && <ProfilePage session={session} />}
      {activeNav === 'employees' && <EmployeesPage role={session.role} />}
      {activeNav === 'departments' && <DepartmentsPage role={session.role} />}
      {activeNav === 'org-chart' && <OrgChartPage />}
      {activeNav === 'attendance' && <AttendancePage session={session} />}
      {activeNav === 'leave' && <LeavePage session={session} />}
      {activeNav === 'payroll' && <PayrollPage role={session.role} />}
      {activeNav === 'reviews-docs' && <ReviewsDocsPage session={session} />}
      {activeNav === 'comms' && <CommsPage role={session.role} onCountChange={() => void refreshBadges(session)} />}
      {activeNav === 'account-requests' && <AccountRequestsPage onUpdated={() => void refreshBadges(session)} />}
      {activeNav === 'accounts' && <AccountsPage />}
      {activeNav === 'audit' && <AuditLogPage />}
      {activeNav === 'settings' && <SettingsPage role={session.role} />}
    </Layout>
  );
}
