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
  if (!headers.has('Content-Type') && options.body) {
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
