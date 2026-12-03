import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Card, EmptyState, Loadable, PageHeader, Pagination, RiskBadge, StatusBadge, Table } from '../../components/ui.jsx';
import { dt, humanize, inr } from '../../utils/format.js';

const STATUSES = ['COMPLETED', 'STEP_UP_REQUIRED', 'REVIEW_PENDING', 'BLOCKED', 'REJECTED', 'FAILED'];

export default function Transactions() {
  const nav = useNavigate();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState('');
  const [q, setQ] = useState('');
  const [term, setTerm] = useState('');
  const state = useApi('/api/transactions', { page, size: 10, status: status || undefined, q: term || undefined });
  return (
    <>
      <PageHeader title="Transaction history" subtitle="All simulated transfers sent and received" />
      <Card>
        <form className="mb-4 flex flex-wrap gap-3" onSubmit={(e) => { e.preventDefault(); setPage(0); setTerm(q.trim()); }}>
          <div className="relative min-w-[14rem] flex-1"><Search size={16} className="absolute left-3 top-2.5 text-slate-500" /><input className="input pl-9" placeholder="Search reference or note" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search transactions" /></div>
          <select className="input w-52" value={status} onChange={(e) => { setPage(0); setStatus(e.target.value); }} aria-label="Filter by status"><option value="">All statuses</option>{STATUSES.map((s) => <option key={s} value={s}>{humanize(s)}</option>)}</select>
          <button className="btn-secondary">Search</button>
        </form>
        <Loadable state={state}>{(p) => (<>
          <Table rows={p.content} onRow={(t) => nav(`/transactions/${t.id}`)} empty={<EmptyState title="No transactions found" hint="Try clearing filters, or send your first transfer." />} columns={[
            { key: 'reference', title: 'Reference', render: (t) => <span className="font-mono text-xs">{t.reference}</span> },
            { key: 'cp', title: 'Counterparty', render: (t) => <span>{t.direction === 'OUTGOING' ? 'To ' : 'From '}{t.counterparty}</span> },
            { key: 'amount', title: 'Amount', render: (t) => <span className={t.direction === 'INCOMING' ? 'text-emerald-400' : ''}>{t.direction === 'INCOMING' ? '+' : '-'}{inr(t.amount)}</span> },
            { key: 'status', title: 'Status', render: (t) => <StatusBadge status={t.status} /> }, { key: 'risk', title: 'Risk', render: (t) => <RiskBadge level={t.riskLevel} /> },
            { key: 'createdAt', title: 'Date', render: (t) => dt(t.createdAt) }]} />
          <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable>
      </Card>
    </>
  );
}
