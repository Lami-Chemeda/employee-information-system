import { useMemo, useState, type ReactNode } from 'react';
import { ArrowDownUp, Download, Search } from 'lucide-react';
import { Input } from './Input';
import { Button } from './Button';
import { exportRowsToCsv } from '@/lib/utils';

export interface Column<T> {
  key: string;
  header: string;
  accessor: (row: T) => string | number | null | undefined;
  render?: (row: T) => ReactNode;
  align?: 'left' | 'right';
}

export function DataTable<T>({
  rows,
  columns,
  rowKey,
  searchPlaceholder = 'Search records...',
  exportFilename,
  emptyMessage = 'No records found.',
  actions,
}: {
  rows: T[];
  columns: Column<T>[];
  rowKey: (row: T, index: number) => string | number;
  searchPlaceholder?: string;
  exportFilename?: string;
  emptyMessage?: string;
  actions?: ReactNode;
}) {
  const [query, setQuery] = useState('');
  const [sortKey, setSortKey] = useState<string | null>(null);
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>('asc');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    const matched = q
      ? rows.filter((row) =>
          columns.some((col) =>
            String(col.accessor(row) ?? '')
              .toLowerCase()
              .includes(q),
          ),
        )
      : rows;

    if (!sortKey) return matched;
    const col = columns.find((c) => c.key === sortKey);
    if (!col) return matched;

    return [...matched].sort((a, b) => {
      const av = col.accessor(a);
      const bv = col.accessor(b);
      if (typeof av === 'number' && typeof bv === 'number') {
        return sortDir === 'asc' ? av - bv : bv - av;
      }
      const cmp = String(av ?? '').localeCompare(String(bv ?? ''), undefined, { numeric: true });
      return sortDir === 'asc' ? cmp : -cmp;
    });
  }, [rows, columns, query, sortKey, sortDir]);

  const toggleSort = (key: string) => {
    if (sortKey === key) {
      setSortDir((d) => (d === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortKey(key);
      setSortDir('asc');
    }
  };

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200/80 bg-white/90 p-3 shadow-xs">
        <div className="relative min-w-[240px] flex-1 max-w-sm">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <Input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={searchPlaceholder}
            className="rounded-xl border-slate-200 bg-slate-50/70 pl-9 focus:bg-white"
          />
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {actions}
          {exportFilename && (
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={() =>
                exportRowsToCsv(
                  exportFilename,
                  columns.map((c) => c.header),
                  filtered.map((r) => columns.map((c) => c.accessor(r))),
                )
              }
            >
              <Download className="h-3.5 w-3.5" />
              Export CSV
            </Button>
          )}
        </div>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-200/50">
        <table className="w-full border-collapse text-left text-sm">
          <thead className="bg-slate-50/90 text-[11px] font-bold uppercase tracking-wider text-slate-500">
            <tr>
              {columns.map((col) => (
                <th
                  key={col.key}
                  scope="col"
                  className={`border-b border-slate-200/80 px-5 py-3.5 whitespace-nowrap ${col.align === 'right' ? 'text-right' : ''}`}
                >
                  <button
                    type="button"
                    onClick={() => toggleSort(col.key)}
                    className="inline-flex items-center gap-1.5 transition-colors hover:text-slate-900"
                  >
                    {col.header}
                    <ArrowDownUp className="h-3 w-3 text-slate-400" />
                  </button>
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {filtered.length === 0 ? (
              <tr>
                <td colSpan={columns.length} className="px-5 py-12 text-center text-sm text-slate-500">
                  {emptyMessage}
                </td>
              </tr>
            ) : (
              filtered.map((row, idx) => (
                <tr
                  key={rowKey(row, idx)}
                  className="transition-colors odd:bg-white even:bg-slate-50/35 hover:bg-indigo-50/45"
                >
                  {columns.map((col) => (
                    <td
                      key={col.key}
                      className={`px-5 py-3.5 text-slate-700 ${col.align === 'right' ? 'text-right tabular-nums' : ''}`}
                    >
                      {col.render ? col.render(row) : (col.accessor(row) ?? '—')}
                    </td>
                  ))}
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
      <div className="flex items-center justify-between px-1 text-xs font-medium text-slate-500">
        <span>
          Showing <strong className="text-slate-700">{filtered.length}</strong> of{' '}
          <strong className="text-slate-700">{rows.length}</strong> record{rows.length === 1 ? '' : 's'}
        </span>
      </div>
    </div>
  );
}
