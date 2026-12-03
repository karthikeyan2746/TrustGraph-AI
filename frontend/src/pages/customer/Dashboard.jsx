import { Link } from 'react-router-dom';
import { AlertTriangle, Ban, ShieldCheck, Wallet as WalletIcon, Send, Clock } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Card, Loadable, PageHeader, SimBanner, StatCard, StatusBadge, RiskBadge, Table, Badge } from '../../components/ui.jsx';
import { SpendChart } from '../../components/Charts.jsx';
import { dt, inr } from '../../utils/format.js';
import { useNavigate } from 'react-router-dom';

export default function Dashboard() {
  const state = useApi('/api/dashboard');
  const nav = useNavigate();
  return (
    <>
      <PageHeader title="Dashboard" subtitle="Your simulated wallet and security at a glance" actions={<Link to="/send" className="btn-primary"><Send size={16} />Send money</Link>} />
      <Loadable state={state}>{(d) => (
        <div className="space-y-6">
          <SimBanner />
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Balance" value={inr(d.wallet.balance)} icon={WalletIcon} hint={`Available ${inr(d.wallet.availableBalance)}`} />
            <StatCard label="Awaiting action" value={d.counts.awaitingAction} icon={Clock} tone="amber" hint="verification or review" />
            <StatCard label="Blocked (14d)" value={d.counts.blocked14d} icon={Ban} tone="red" />
            <StatCard label="Protection" value={d.security.protectionStatus} icon={ShieldCheck} tone={d.security.protectionStatus === 'STRONG' ? 'brand' : 'amber'} hint={`${d.counts.unreadAlerts} unread alert(s)`} />
          </div>
          {d.security.recommendations.length > 0 && d.counts.unreadAlerts > 0 && (
            <div className="flex items-start gap-3 rounded-lg border border-amber-500/30 bg-amber-500/10 p-4 text-sm text-amber-100"><AlertTriangle size={18} className="mt-0.5 shrink-0" /><div>You have {d.counts.unreadAlerts} unacknowledged security alert(s). <Link to="/notifications" className="underline">Review them</Link>.</div></div>
          )}
          <div className="grid gap-6 xl:grid-cols-3">
            <Card title="Money in / out - last 14 days" className="xl:col-span-2"><SpendChart data={d.daily} /></Card>
            <Card title="Security recommendations"><ul className="space-y-2 text-sm text-slate-300">{d.security.recommendations.slice(0, 4).map((r) => <li key={r} className="flex gap-2"><span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-brand-400" />{r}</li>)}</ul><Link to="/security" className="mt-4 inline-block text-sm text-brand-400 hover:underline">Open Security Centre</Link></Card>
          </div>
          <Card title="Recent activity" action={<Link to="/transactions" className="text-sm text-brand-400 hover:underline">View all</Link>}>
            <Table rows={d.recent} onRow={(t) => nav(`/transactions/${t.id}`)} columns={[
              { key: 'reference', title: 'Reference', render: (t) => <span className="font-mono text-xs">{t.reference}</span> },
              { key: 'counterparty', title: 'Counterparty', render: (t) => <span>{t.direction === 'OUTGOING' ? 'To ' : 'From '}{t.counterparty}</span> },
              { key: 'amount', title: 'Amount', render: (t) => <span className={t.direction === 'OUTGOING' ? 'text-slate-100' : 'text-emerald-400'}>{t.direction === 'OUTGOING' ? '-' : '+'}{inr(t.amount)}</span> },
              { key: 'status', title: 'Status', render: (t) => <StatusBadge status={t.status} /> },
              { key: 'risk', title: 'Risk', render: (t) => <RiskBadge level={t.riskLevel} /> },
              { key: 'createdAt', title: 'Date', render: (t) => dt(t.createdAt) }]} />
          </Card>
        </div>)}</Loadable>
    </>
  );
}
