import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Landmark, PiggyBank, Lock } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Badge, Card, Loadable, PageHeader, Pagination, SimBanner, StatCard, StatusBadge, Table } from '../../components/ui.jsx';
import { dt, inr } from '../../utils/format.js';

export default function Wallet() {
  const [page, setPage] = useState(0);
  const nav = useNavigate();
  const w = useApi('/api/wallet');
  const ledger = useApi('/api/wallet/ledger', { page, size: 10 });
  const pending = useApi('/api/transactions/pending');
  return (
    <>
      <PageHeader title="Wallet" subtitle="Simulated balance, pending transfers and double-entry ledger" />
      <div className="space-y-6">
        <SimBanner />
        <Loadable state={w}>{(d) => (
          <div className="grid gap-4 sm:grid-cols-3">
            <StatCard label="Wallet balance" value={inr(d.balance)} icon={Landmark} />
            <StatCard label="Available balance" value={inr(d.availableBalance)} icon={PiggyBank} tone="azure" hint="After funds held for pending transfers" />
            <StatCard label="Held for pending" value={inr(d.reserved)} icon={Lock} tone="amber" />
          </div>)}</Loadable>
        <Card title="Pending transactions">
          <Loadable state={pending}>{(rows) => <Table rows={rows} onRow={(t) => nav(`/transactions/${t.id}`)} empty={<p className="py-8 text-center text-sm text-slate-500">No transfers are waiting for verification or review.</p>}
            columns={[{ key: 'reference', title: 'Reference', render: (t) => <span className="font-mono text-xs">{t.reference}</span> }, { key: 'counterparty', title: 'To' },
              { key: 'amount', title: 'Amount', render: (t) => inr(t.amount) }, { key: 'status', title: 'Status', render: (t) => <StatusBadge status={t.status} /> }, { key: 'createdAt', title: 'Created', render: (t) => dt(t.createdAt) }]} />}</Loadable>
        </Card>
        <Card title="Ledger entries (double-entry)">
          <Loadable state={ledger}>{(p) => (<>
            <Table rows={p.content} columns={[
              { key: 'createdAt', title: 'Date', render: (e) => dt(e.createdAt) }, { key: 'reference', title: 'Transaction', render: (e) => <span className="font-mono text-xs">{e.reference}</span> },
              { key: 'type', title: 'Type', render: (e) => <Badge tone={e.type === 'CREDIT' ? 'green' : 'blue'}>{e.type}</Badge> },
              { key: 'amount', title: 'Amount', render: (e) => <span className={e.type === 'CREDIT' ? 'text-emerald-400' : ''}>{e.type === 'CREDIT' ? '+' : '-'}{inr(e.amount)}</span> },
              { key: 'balanceAfter', title: 'Balance after', render: (e) => inr(e.balanceAfter) }]} />
            <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable>
        </Card>
      </div>
    </>
  );
}
