import { useEffect, useState } from 'react';
import { Bell, CheckCheck, Megaphone, Plus, Trash2 } from 'lucide-react';
import type { AnnouncementRow, NotificationRow, Role } from '@/types/eis';
import { api } from '@/lib/api';
import { formatDateTime } from '@/lib/utils';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardHeader } from '@/components/ui/Card';
import { Field, Input, Select, Textarea } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

export function CommsPage({ role, onCountChange }: { role: Role; onCountChange: () => void }) {
  const isHr = role === 'ADMIN' || role === 'HR';
  const [notifs, setNotifs] = useState<NotificationRow[]>([]);
  const [news, setNews] = useState<AnnouncementRow[]>([]);
  const [modal, setModal] = useState(false);
  const [form, setForm] = useState({
    title: '', body: '', audienceRole: 'ALL',
    publishDate: new Date().toISOString().slice(0, 10), expiryDate: '',
  });
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    try {
      const [n, a] = await Promise.all([
        api<NotificationRow[]>('/api/notifications'),
        api<AnnouncementRow[]>('/api/announcements'),
      ]);
      setNotifs(n);
      setNews(a);
      onCountChange();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Failed to load communications');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function markRead(id: number) {
    await api(`/api/notifications/${id}/read`, { method: 'POST' });
    await load();
  }

  async function markAll() {
    await api('/api/notifications/read-all', { method: 'POST' });
    await load();
  }

  async function publish(ev: React.FormEvent) {
    ev.preventDefault();
    try {
      await api('/api/announcements', {
        method: 'POST',
        body: JSON.stringify({ ...form, expiryDate: form.expiryDate || null }),
      });
      setModal(false);
      setForm({ title: '', body: '', audienceRole: 'ALL', publishDate: new Date().toISOString().slice(0, 10), expiryDate: '' });
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Publish failed');
    }
  }

  async function delNews(id: number) {
    await api(`/api/announcements/${id}`, { method: 'DELETE' });
    await load();
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Communications"
        title="Notifications & Announcements"
        description="Real-time workflow alerts, leave/payroll updates, and role-targeted company announcements."
        icon={Bell}
        actions={
          <>
            <Button size="sm" variant="secondary" onClick={() => void markAll()}>
              <CheckCheck className="h-4 w-4" />Mark All Read
            </Button>
            {isHr && (
              <Button size="sm" onClick={() => setModal(true)}>
                <Plus className="h-4 w-4" />Publish News
              </Button>
            )}
          </>
        }
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Bell className="h-4 w-4 text-indigo-600" />
              <h4 className="font-bold text-slate-900">Inbox Notifications</h4>
            </div>
            <Badge status={notifs.some((n) => !n.read) ? 'PENDING' : 'INFO'}>
              {notifs.filter((n) => !n.read).length} unread
            </Badge>
          </CardHeader>
          <CardContent className="space-y-3">
            {notifs.length === 0 ? <p className="text-sm text-slate-500">No notifications yet.</p> : notifs.map((n) => (
              <div
                key={n.id}
                className={`rounded-xl border p-4 transition-colors ${
                  n.read
                    ? 'border-slate-100 bg-white'
                    : 'border-indigo-200 border-l-4 border-l-indigo-600 bg-indigo-50/40'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-bold text-sm text-slate-900">{n.title}</span>
                      <Badge status={n.category} />
                    </div>
                    <p className="mt-1 text-xs text-slate-600">{n.message}</p>
                    <p className="mt-1.5 text-[11px] text-slate-400">{formatDateTime(n.createdAt)}</p>
                  </div>
                  {!n.read && <Button size="sm" variant="secondary" onClick={() => void markRead(n.id)}>Mark Read</Button>}
                </div>
              </div>
            ))}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Megaphone className="h-4 w-4 text-blue-600" />
              <h4 className="font-bold text-slate-900">Company Announcements</h4>
            </div>
            <Badge tone="blue">{news.length} active</Badge>
          </CardHeader>
          <CardContent className="space-y-3">
            {news.length === 0 ? <p className="text-sm text-slate-500">No active announcements.</p> : news.map((a) => (
              <div key={a.id} className="rounded-xl border border-slate-200/80 border-l-4 border-l-blue-600 bg-slate-50/80 p-4">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h5 className="font-extrabold text-slate-900">{a.title}</h5>
                      <Badge status={a.audienceRole} />
                    </div>
                    <p className="mt-1.5 text-sm text-slate-700 whitespace-pre-line">{a.body}</p>
                    <p className="mt-2 text-xs text-slate-400">Published {a.publishDate} by {a.createdBy}</p>
                  </div>
                  {isHr && <Button size="sm" variant="ghost" onClick={() => void delNews(a.id)}><Trash2 className="h-4 w-4 text-rose-600" /></Button>}
                </div>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>

      <Modal open={modal} onClose={() => setModal(false)} title="Publish Announcement">
        <form onSubmit={publish} className="space-y-4">
          <Field label="Title"><Input required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} /></Field>
          <div className="grid gap-4 sm:grid-cols-3">
            <Field label="Audience">
              <Select value={form.audienceRole} onChange={(e) => setForm({ ...form, audienceRole: e.target.value })}>
                <option value="ALL">ALL</option>
                <option value="STAFF">STAFF</option>
                <option value="MANAGER">MANAGER</option>
                <option value="HR">HR</option>
              </Select>
            </Field>
            <Field label="Publish Date"><Input type="date" required value={form.publishDate} onChange={(e) => setForm({ ...form, publishDate: e.target.value })} /></Field>
            <Field label="Expiry Date"><Input type="date" value={form.expiryDate} onChange={(e) => setForm({ ...form, expiryDate: e.target.value })} /></Field>
          </div>
          <Field label="Body"><Textarea required value={form.body} onChange={(e) => setForm({ ...form, body: e.target.value })} /></Field>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setModal(false)}>Cancel</Button>
            <Button type="submit">Publish Announcement</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
