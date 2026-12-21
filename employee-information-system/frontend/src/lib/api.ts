import type { AuthSession } from '@/types/eis';

const STORAGE_KEY = 'eis_session_v2';

export function getStoredSession(): AuthSession | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as AuthSession) : null;
  } catch {
    return null;
  }
}

export function saveSession(session: AuthSession | null): void {
  if (!session) {
    localStorage.removeItem(STORAGE_KEY);
  } else {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  }
}

export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const session = getStoredSession();
  const headers = new Headers(options.headers);
  if (!headers.has('Content-Type') && options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }
  if (session?.token) {
    headers.set('Authorization', `Bearer ${session.token}`);
  }

  const res = await fetch(path, { ...options, headers });
  const text = await res.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { message: text };
  }

  if (!res.ok) {
    const errObj = data as { error?: string; message?: string; fields?: Record<string, string> } | null;
    const fieldMsg = errObj?.fields
      ? Object.entries(errObj.fields)
          .map(([k, v]) => `${k}: ${v}`)
          .join('; ')
      : '';
    const rawMsg = fieldMsg || errObj?.error || errObj?.message || '';
    const msg =
      rawMsg ||
      (res.status >= 500 && !text
        ? 'Backend server on port 8080 is not ready or unreachable. Wait a few seconds and click Refresh.'
        : `Request failed (${res.status})`);
    if (res.status === 401 && path !== '/api/auth/login') {
      saveSession(null);
      window.dispatchEvent(new CustomEvent('eis:unauthorized'));
    }
    throw new Error(msg);
  }
  return data as T;
}

export async function apiUpload(category: 'documents' | 'photos' | 'leave', file: File): Promise<{ url: string; originalName: string }> {
  const form = new FormData();
  form.append('file', file);
  return api<{ url: string; originalName: string }>(`/api/files/upload?category=${category}`, {
    method: 'POST',
    body: form,
  });
}

export async function apiDownload(path: string, filename: string): Promise<void> {
  const session = getStoredSession();
  const headers = new Headers();
  if (session?.token) {
    headers.set('Authorization', `Bearer ${session.token}`);
  }
  const res = await fetch(path, { headers });
  if (!res.ok) {
    throw new Error(`Download failed (${res.status})`);
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
