import { useEffect, useState } from 'react';
import { Check, Download, FileCheck2, FilePlus2, Star, Trash2, Upload } from 'lucide-react';
import type { AuthSession, EmployeeView } from '@/types/eis';
import { api, apiDownload, apiUpload } from '@/lib/api';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { DataTable, type Column } from '@/components/ui/DataTable';
import { Field, Input, Select, Textarea } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { PageHeader } from '@/components/ui/PageHeader';

interface ReviewRow {
  id: number;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  reviewerName: string;
  reviewPeriod: string;
  qualityScore: number;
  productivityScore: number;
  teamworkScore: number;
  communicationScore: number;
  punctualityScore: number;
  rating: number;
  status: string;
  reviewedAt: string;
  strengths: string;
  improvements: string;
}

interface DocRow {
  id: number;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  docType: string;
  title: string;
  filePath: string;
  issueDate: string | null;
  expiryDate: string | null;
  uploadedBy: string;
}

export function ReviewsDocsPage({ session }: { session: AuthSession }) {
  const isHr = session.role === 'ADMIN' || session.role === 'HR';
  const canReview = isHr || session.role === 'MANAGER';
  const [tab, setTab] = useState<'reviews' | 'documents'>('reviews');
  const [reviews, setReviews] = useState<ReviewRow[]>([]);
  const [docs, setDocs] = useState<DocRow[]>([]);
  const [emps, setEmps] = useState<EmployeeView[]>([]);

  const [revModal, setRevModal] = useState(false);
  const [revForm, setRevForm] = useState({
    employeeId: '', reviewPeriod: '2026 Q1',
    qualityScore: 4, productivityScore: 4, teamworkScore: 4, communicationScore: 4, punctualityScore: 4,
    goalsSummary: '', strengths: '', improvements: '', reviewedAt: new Date().toISOString().slice(0, 10),
  });

  const [docModal, setDocModal] = useState(false);
  const [docForm, setDocForm] = useState({
    employeeId: '', docType: 'CONTRACT', title: '', filePath: '', issueDate: '', expiryDate: '', notes: '',
  });
  const [uploading, setUploading] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function load() {
    setErr(null);
    try {
      const [r, d, e] = await Promise.all([
        api<ReviewRow[]>('/api/reviews'),
        api<DocRow[]>('/api/documents'),
        canReview ? api<EmployeeView[]>('/api/employees') : Promise.resolve([]),
      ]);
      setReviews(r);
      setDocs(d);
      setEmps(e);
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Failed to load data');
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function saveReview(ev: React.FormEvent) {
    ev.preventDefault();
    try {
      await api('/api/reviews', {
        method: 'POST',
        body: JSON.stringify({ ...revForm, employeeId: Number(revForm.employeeId) }),
      });
      setMsg('Performance review submitted.');
      setRevModal(false);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Review save failed');
    }
  }

  async function acknowledge(id: number) {
    try {
      await api(`/api/reviews/${id}/acknowledge`, { method: 'POST' });
      setMsg('Performance review acknowledged.');
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Acknowledge failed');
    }
  }

  async function saveDoc(ev: React.FormEvent) {
    ev.preventDefault();
    try {
      await api('/api/documents', {
        method: 'POST',
        body: JSON.stringify({
          ...docForm,
          employeeId: Number(docForm.employeeId),
          issueDate: docForm.issueDate || null,
          expiryDate: docForm.expiryDate || null,
        }),
      });
      setMsg('Document saved to employee vault.');
      setDocModal(false);
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Document save failed');
    }
  }

  async function deleteDoc(id: number) {
    if (!window.confirm('Delete this document record?')) return;
    try {
      await api(`/api/documents/${id}`, { method: 'DELETE' });
      setMsg('Document record removed.');
      await load();
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : 'Delete failed');
    }
  }

  const reviewCols: Column<ReviewRow>[] = [
    { key: 'emp', header: 'Employee', accessor: (r) => `${r.employeeCode} ${r.employeeName}`, render: (r) => <div><p className="font-bold text-slate-900">{r.employeeName}</p><p className="text-xs text-slate-500">{r.employeeCode}</p></div> },
    { key: 'period', header: 'Period', accessor: (r) => r.reviewPeriod, render: (r) => <span className="font-semibold text-slate-800">{r.reviewPeriod}</span> },
    {
      key: 'rating', header: 'Composite Score', accessor: (r) => r.rating,
      render: (r) => (
        <div className="flex items-center gap-2.5 min-w-[140px]">
          <div className="h-2 flex-1 overflow-hidden rounded-full bg-slate-100">
            <div className="h-full rounded-full bg-gradient-to-r from-amber-400 to-emerald-500" style={{ width: `${(r.rating / 5) * 100}%` }} />
          </div>
          <span className="font-extrabold text-indigo-700 tabular-nums">{r.rating}/5</span>
        </div>
      ),
    },
    { key: 'reviewer', header: 'Reviewer', accessor: (r) => r.reviewerName },
    { key: 'status', header: 'Status', accessor: (r) => r.status, render: (r) => <Badge status={r.status} /> },
    {
      key: 'actions', header: 'Action', accessor: () => '',
      render: (r) => r.employeeId === session.employeeId && r.status === 'SUBMITTED' ? (
        <Button size="sm" variant="success" onClick={() => void acknowledge(r.id)}><Check className="h-3.5 w-3.5" />Acknowledge</Button>
      ) : null,
    },
  ];

  const docCols: Column<DocRow>[] = [
    { key: 'emp', header: 'Employee', accessor: (r) => `${r.employeeCode} ${r.employeeName}`, render: (r) => <div><p className="font-bold text-slate-900">{r.employeeName}</p><p className="text-xs text-slate-500">{r.employeeCode}</p></div> },
    { key: 'type', header: 'Type', accessor: (r) => r.docType, render: (r) => <Badge tone="purple">{r.docType}</Badge> },
    { key: 'title', header: 'Title', accessor: (r) => r.title, render: (r) => <span className="font-semibold text-slate-900">{r.title}</span> },
    { key: 'expiry', header: 'Expiry Date', accessor: (r) => r.expiryDate || '—' },
    {
      key: 'path', header: 'Document File', accessor: (r) => r.filePath || '—',
      render: (r) => r.filePath?.startsWith('/api/files/') ? (
        <Button size="sm" variant="secondary" onClick={() => void apiDownload(`${r.filePath}?download=true`, `${r.title.replace(/\s+/g, '_')}`)}>
          <Download className="h-3.5 w-3.5 text-indigo-600" />Download
        </Button>
      ) : (
        <span className="text-xs text-slate-500">{r.filePath || '—'}</span>
      ),
    },
    ...(isHr ? [{
      key: 'actions', header: 'Delete', accessor: () => '',
      render: (r: DocRow) => <Button size="sm" variant="secondary" onClick={() => void deleteDoc(r.id)}><Trash2 className="h-3.5 w-3.5 text-rose-600" /></Button>,
    }] : []),
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Talent & Compliance"
        title="Performance Reviews & Document Vault"
        description="5-criteria performance evaluations with employee acknowledgment and tracked compliance document expiry dates."
        icon={FileCheck2}
        actions={
          <>
            {tab === 'reviews' && canReview && (
              <Button size="sm" onClick={() => setRevModal(true)}><Star className="h-4 w-4" />New Review</Button>
            )}
            {tab === 'documents' && isHr && (
              <Button size="sm" onClick={() => setDocModal(true)}><FilePlus2 className="h-4 w-4" />Add Document</Button>
            )}
          </>
        }
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-700">{err}</div>}
      {msg && <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{msg}</div>}

      <div className="inline-flex rounded-2xl border border-slate-200/80 bg-white p-1.5 shadow-xs">
        <Button size="sm" variant={tab === 'reviews' ? 'primary' : 'ghost'} onClick={() => setTab('reviews')}>
          <Star className="h-4 w-4" />Performance Reviews ({reviews.length})
        </Button>
        <Button size="sm" variant={tab === 'documents' ? 'primary' : 'ghost'} onClick={() => setTab('documents')}>
          <FilePlus2 className="h-4 w-4" />Employee Documents ({docs.length})
        </Button>
      </div>

      {tab === 'reviews' ? (
        <DataTable rows={reviews} columns={reviewCols} rowKey={(r) => r.id} exportFilename="eis-reviews.csv" />
      ) : (
        <DataTable rows={docs} columns={docCols} rowKey={(r) => r.id} exportFilename="eis-documents.csv" />
      )}

      <Modal open={revModal} onClose={() => setRevModal(false)} title="Submit 5-Criteria Performance Review">
        <form onSubmit={saveReview} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <Field label="Employee" className="sm:col-span-2">
              <Select required value={revForm.employeeId} onChange={(e) => setRevForm({ ...revForm, employeeId: e.target.value })}>
                <option value="">-- Select Employee --</option>
                {emps.map((e) => <option key={e.id} value={e.id}>{e.fullName} ({e.employeeCode})</option>)}
              </Select>
            </Field>
            <Field label="Review Period"><Input required value={revForm.reviewPeriod} onChange={(e) => setRevForm({ ...revForm, reviewPeriod: e.target.value })} /></Field>
          </div>
          <div className="grid gap-3 sm:grid-cols-5">
            {([
              ['qualityScore', 'Quality'],
              ['productivityScore', 'Productivity'],
              ['teamworkScore', 'Teamwork'],
              ['communicationScore', 'Comm.'],
              ['punctualityScore', 'Punctuality'],
            ] as const).map(([key, label]) => (
              <Field key={key} label={`${label} (1-5)`}>
                <Input type="number" min={1} max={5} required value={revForm[key]} onChange={(e) => setRevForm({ ...revForm, [key]: Number(e.target.value) })} />
              </Field>
            ))}
          </div>
          <Field label="Goals Summary"><Textarea value={revForm.goalsSummary} onChange={(e) => setRevForm({ ...revForm, goalsSummary: e.target.value })} /></Field>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Strengths"><Textarea value={revForm.strengths} onChange={(e) => setRevForm({ ...revForm, strengths: e.target.value })} /></Field>
            <Field label="Areas for Improvement"><Textarea value={revForm.improvements} onChange={(e) => setRevForm({ ...revForm, improvements: e.target.value })} /></Field>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setRevModal(false)}>Cancel</Button>
            <Button type="submit">Submit Review</Button>
          </div>
        </form>
      </Modal>

      <Modal open={docModal} onClose={() => setDocModal(false)} title="Add Employee Document">
        <form onSubmit={saveDoc} className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Employee">
              <Select required value={docForm.employeeId} onChange={(e) => setDocForm({ ...docForm, employeeId: e.target.value })}>
                <option value="">-- Select Employee --</option>
                {emps.map((e) => <option key={e.id} value={e.id}>{e.fullName} ({e.employeeCode})</option>)}
              </Select>
            </Field>
            <Field label="Document Type">
              <Select value={docForm.docType} onChange={(e) => setDocForm({ ...docForm, docType: e.target.value })}>
                <option value="CONTRACT">CONTRACT</option>
                <option value="ID">ID</option>
                <option value="CERTIFICATE">CERTIFICATE</option>
                <option value="WARNING">WARNING</option>
                <option value="OTHER">OTHER</option>
              </Select>
            </Field>
          </div>
          <Field label="Title"><Input required value={docForm.title} onChange={(e) => setDocForm({ ...docForm, title: e.target.value })} /></Field>
          <Field label="Document File" hint="Upload PDF/image/Word file directly or enter path">
            <div className="space-y-2">
              <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                <Upload className="h-3.5 w-3.5 text-indigo-600" />
                {uploading ? 'Uploading...' : 'Upload Document File'}
                <input
                  type="file"
                  accept=".pdf,.png,.jpg,.jpeg,.webp,.doc,.docx"
                  className="hidden"
                  onChange={async (e) => {
                    const file = e.target.files?.[0];
                    if (!file) return;
                    setUploading(true);
                    try {
                      const up = await apiUpload('documents', file);
                      setDocForm((prev) => ({
                        ...prev,
                        filePath: up.url,
                        title: prev.title || file.name.replace(/\.[^.]+$/, ''),
                      }));
                    } catch (ex) {
                      setErr(ex instanceof Error ? ex.message : 'Upload failed');
                    } finally {
                      setUploading(false);
                    }
                  }}
                />
              </label>
              <Input
                placeholder="Uploaded document URL appears here..."
                value={docForm.filePath}
                onChange={(e) => setDocForm({ ...docForm, filePath: e.target.value })}
              />
            </div>
          </Field>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Issue Date"><Input type="date" value={docForm.issueDate} onChange={(e) => setDocForm({ ...docForm, issueDate: e.target.value })} /></Field>
            <Field label="Expiry Date"><Input type="date" value={docForm.expiryDate} onChange={(e) => setDocForm({ ...docForm, expiryDate: e.target.value })} /></Field>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setDocModal(false)}>Cancel</Button>
            <Button type="submit">Save Document</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
