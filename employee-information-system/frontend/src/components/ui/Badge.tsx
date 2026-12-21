import type { HTMLAttributes } from 'react';
import { cn } from '@/lib/utils';

type Tone = 'neutral' | 'blue' | 'green' | 'amber' | 'red' | 'purple';

const TONES: Record<Tone, { pill: string; dot: string }> = {
  neutral: { pill: 'bg-slate-100 text-slate-700 border-slate-200/80', dot: 'bg-slate-500' },
  blue: { pill: 'bg-blue-50 text-blue-700 border-blue-200/80', dot: 'bg-blue-500' },
  green: { pill: 'bg-emerald-50 text-emerald-700 border-emerald-200/80', dot: 'bg-emerald-500' },
  amber: { pill: 'bg-amber-50 text-amber-800 border-amber-200/80', dot: 'bg-amber-500' },
  red: { pill: 'bg-rose-50 text-rose-700 border-rose-200/80', dot: 'bg-rose-500' },
  purple: { pill: 'bg-indigo-50 text-indigo-700 border-indigo-200/80', dot: 'bg-indigo-500' },
};

export function toneForStatus(status: string): Tone {
  const s = status.toUpperCase();
  if (['ACTIVE', 'APPROVED', 'FINALIZED', 'PRESENT', 'ACKNOWLEDGED', 'SUCCESS', 'INFO'].includes(s)) return 'green';
  if (['PENDING', 'MANAGER_APPROVED', 'DRAFT', 'LATE', 'HALF_DAY', 'WARNING', 'WARN'].includes(s)) return 'amber';
  if (['REJECTED', 'TERMINATED', 'MISSED_CHECKOUT', 'ABSENT', 'CRITICAL', 'FAILED', 'CANCELLED'].includes(s)) return 'red';
  if (['ADMIN', 'HR', 'MANAGER', 'ON_LEAVE', 'SUBMITTED'].includes(s)) return 'blue';
  return 'neutral';
}

export function Badge({
  tone,
  status,
  className,
  children,
  ...props
}: HTMLAttributes<HTMLSpanElement> & { tone?: Tone; status?: string }) {
  const resolved = tone ?? (status ? toneForStatus(status) : 'neutral');
  const style = TONES[resolved];
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-bold tracking-wide whitespace-nowrap',
        style.pill,
        className,
      )}
      {...props}
    >
      <span className={cn('h-1.5 w-1.5 rounded-full', style.dot)} aria-hidden="true" />
      {children ?? status}
    </span>
  );
}
