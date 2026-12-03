import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search } from 'lucide-react';
import useApi from '../hooks/useApi.js';
import { Badge, Card, EmptyState, Loadable, Pagination, RiskBadge, RiskMeter, Table } from './ui.jsx';
import { dt, humanize, inr } from '../utils/format.js';

const CASE_TONE = { OPEN: 'orange', IN_REVIEW: 'blue', ESCALATED: 'red', APPROVED: 'green', REJECTED: 'red', CLOSED: 'slate' };
export const CaseStatusBadge = ({ status }) => <Badge tone={CASE_TONE[status] || 'slate'}>{humanize(status)}</Badge>;

export default function CaseList({ initialFilter = 'ACTIVE', filters, empty }) {
  const nav = useNavigate();
  const [filter, setFilter] = useState(initialFilter);
  const [page, setPage] = useState(0);
  const [q, setQ] = useState('');
  const [term, setTerm] = useState('');
  const state = useApi('/api/analyst/cases', { filter, q: term || undefined, page, size: 10 });
  return (
    <Card>
      <form className="mb-4 flex flex-wrap gap-3" onSubmit={(e) => { e.preventDefault(); setPage(0); setTerm(q.trim()); }}>
        <div className="relative min-w-[14rem] flex-1"><Search size={16} className="absolute left-3 top-2.5 text-slate-500" /><input className="input pl-9" placeholder="Search by transaction reference" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search cases" /></div>
        {filters && <select className="input w-52" value={filter} onChange={(e) => { setPage(0); setFilter(e.target.value); }} aria-label="Case filter">{filters.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>}
        <button className="btn-secondary">Search</button>
      </form>
      <Loadable state={state}>{(p) => (<>
        <Table rows={p.content} onRow={(c) => nav(`/analyst/cases/${c.id}`)} empty={empty || <EmptyState title="No cases" hint="Nothing matches this view." />} columns={[
          { key: 'reference', title: 'Transaction', render: (c) => <span className="font-mono text-xs">{c.reference}</span> },
          { key: 'cust', title: 'Customer / Recipient', render: (c) => <span className="font-mono text-xs">{c.customerAccount} <span className="text-slate-500">to</span> {c.recipientAccount}</span> },
          { key: 'amount', title: 'Amount', render: (c) => inr(c.amount) }, { key: 'risk', title: 'Risk', render: (c) => <div className="flex items-center gap-2"><RiskMeter score={c.riskScore} /><RiskBadge level={c.riskLevel} /></div> },
          { key: 'status', title: 'Case', render: (c) => <span className="flex gap-1"><CaseStatusBadge status={c.status} />{c.investigated && <Badge tone="blue">Investigated</Badge>}</span> },
          { key: 'transactionAt', title: 'Transaction time', render: (c) => dt(c.transactionAt) }]} />
        <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable>
    </Card>
  );
}
