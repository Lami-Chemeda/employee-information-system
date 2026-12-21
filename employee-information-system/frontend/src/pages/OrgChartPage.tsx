import { useEffect, useState } from 'react';
import { Network, User } from 'lucide-react';
import type { OrgChartNode } from '@/types/eis';
import { api } from '@/lib/api';
import { Badge } from '@/components/ui/Badge';
import { Card } from '@/components/ui/Card';
import { PageHeader } from '@/components/ui/PageHeader';

function TreeBranch({
  node,
  childrenMap,
  depth = 0,
}: {
  node: OrgChartNode;
  childrenMap: Map<number | null, OrgChartNode[]>;
  depth?: number;
}) {
  const reports = childrenMap.get(node.id) ?? [];
  return (
    <div className={depth > 0 ? 'ml-6 border-l-2 border-indigo-100 pl-5 pt-3' : 'pt-2'}>
      <Card className="inline-flex min-w-[260px] max-w-md items-center justify-between gap-4 p-4 border-l-4 border-l-indigo-600">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-blue-600 to-indigo-600 text-white font-bold">
            <User className="h-5 w-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <p className="font-bold text-slate-900">{node.fullName}</p>
              <span className="font-mono text-[11px] font-semibold text-indigo-600">{node.employeeCode}</span>
            </div>
            <p className="text-xs text-slate-500">
              {node.jobTitle || 'Staff Member'} &bull; {node.departmentName || 'Unassigned'}
            </p>
          </div>
        </div>
        <div className="flex flex-col items-end gap-1">
          <Badge status={node.employmentStatus} />
          {reports.length > 0 && (
            <span className="text-[11px] font-semibold text-slate-500">
              {reports.length} direct report{reports.length === 1 ? '' : 's'}
            </span>
          )}
        </div>
      </Card>
      {reports.length > 0 && (
        <div className="space-y-1">
          {reports.map((child) => (
            <TreeBranch key={child.id} node={child} childrenMap={childrenMap} depth={depth + 1} />
          ))}
        </div>
      )}
    </div>
  );
}

export function OrgChartPage() {
  const [nodes, setNodes] = useState<OrgChartNode[]>([]);
  const [err, setErr] = useState<string | null>(null);

  useEffect(() => {
    api<OrgChartNode[]>('/api/org-chart')
      .then(setNodes)
      .catch((e) => setErr(e instanceof Error ? e.message : 'Failed to load org chart'));
  }, []);

  const validIds = new Set(nodes.map((n) => n.id));
  const childrenMap = new Map<number | null, OrgChartNode[]>();
  for (const n of nodes) {
    const parentKey = n.managerId && validIds.has(n.managerId) && n.managerId !== n.id ? n.managerId : null;
    const list = childrenMap.get(parentKey) ?? [];
    list.push(n);
    childrenMap.set(parentKey, list);
  }
  const roots = childrenMap.get(null) ?? [];

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Hierarchy"
        title="Organization Reporting Chart"
        description="Live reporting hierarchy generated from employee manager assignments and departments."
        icon={Network}
      />

      {err && <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">{err}</div>}

      {nodes.length === 0 ? (
        <Card className="p-10 text-center text-sm text-slate-500">No active employee nodes found.</Card>
      ) : (
        <div className="space-y-4">
          {roots.map((root) => (
            <TreeBranch key={root.id} node={root} childrenMap={childrenMap} />
          ))}
        </div>
      )}
    </div>
  );
}
