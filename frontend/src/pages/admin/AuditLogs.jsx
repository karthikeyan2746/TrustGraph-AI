import { useState } from 'react';
import { Search } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Card, Loadable, PageHeader, Pagination, Table, Badge } from '../../components/ui.jsx';
import { dt } from '../../utils/format.js';

const ACTIONS = ['LOGIN', 'USER_REGISTERED', 'ACCESS_DENIED', 'TRANSFER_INITIATED', 'FRAUD_DECISION', 'TRANSFER_COMPLETED', 'TRANSFER_FAILED', 'TRANSFER_REJECTED_INSUFFICIENT_BALANCE', 'STEP_UP_VERIFIED', 'STEP_UP_FAILED', 'CASE_APPROVED', 'CASE_REJECTED', 'CASE_ESCALATED', 'CASE_NOTE_ADDED', 'BENEFICIARY_FLAGGED', 'BENEFICIARY_ADDED', 'CONFIG_UPDATED', 'FRAUD_RULE_UPDATED', 'USER_STATUS_CHANGED', 'STAFF_CREATED', 'PASSWORD_CHANGED', 'ACCOUNT_LOCKED', 'REFRESH_TOKEN_REUSE_DETECTED'];
export default function AuditLogs() {
  const [page, setPage] = useState(0);
  const [action, setAction] = useState('');
  const [q, setQ] = useState('');
  const [term, setTerm] = useState('');
  const state = useApi('/api/admin/audit-logs', { action: action || undefined, q: term || undefined, page, size: 20 });
  return (
    <>
      <PageHeader title="Audit logs" subtitle="Append-only record of security-relevant actions" />
      <Card>
        <form className="mb-4 flex flex-wrap gap-3" onSubmit={(e) => { e.preventDefault(); setPage(0); setTerm(q.trim()); }}>
          <div className="relative min-w-[14rem] flex-1"><Search size={16} className="absolute left-3 top-2.5 text-slate-500" /><input className="input pl-9" placeholder="Search actor or details" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search audit logs" /></div>
          <select className="input w-64" value={action} onChange={(e) => { setPage(0); setAction(e.target.value); }} aria-label="Filter by action"><option value="">All actions</option>{ACTIONS.map((a) => <option key={a}>{a}</option>)}</select><button className="btn-secondary">Search</button></form>
        <Loadable state={state}>{(p) => (<>
          <Table rows={p.content} columns={[{ key: 'createdAt', title: 'Time', render: (a) => dt(a.createdAt) }, { key: 'actor', title: 'Actor', render: (a) => <div><p>{a.actor || 'anonymous'}</p><p className="text-xs text-slate-500">{a.role}</p></div> },
            { key: 'action', title: 'Action', render: (a) => <Badge tone={a.action === 'ACCESS_DENIED' || a.action.includes('REUSE') ? 'red' : 'blue'}>{a.action}</Badge> }, { key: 'entity', title: 'Entity', render: (a) => (a.entityType ? `${a.entityType} ${a.entityId || ''}` : '-') },
            { key: 'details', title: 'Details', render: (a) => <span className="text-xs text-slate-400">{a.details}</span> }, { key: 'ip', title: 'IP' }]} />
          <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable>
      </Card>
    </>
  );
}
