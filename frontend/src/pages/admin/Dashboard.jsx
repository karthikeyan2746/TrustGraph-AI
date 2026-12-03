import { Ban, Banknote, Briefcase, ShieldAlert, Users, Wallet } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Card, Loadable, PageHeader, StatCard } from '../../components/ui.jsx';
import { AmountDistribution, DailyActivity, FraudTrend, NormalVsSuspicious, RiskDistribution, VolumeChart } from '../../components/Charts.jsx';
import { inr } from '../../utils/format.js';

export default function AdminDashboard() {
  const state = useApi('/api/admin/dashboard');
  return (
    <>
      <PageHeader title="Administrator dashboard" subtitle="Platform-wide activity and fraud analytics (last 30 days)" />
      <Loadable state={state}>{(d) => (
        <div className="space-y-6">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            <StatCard label="Registered customers" value={d.customers} icon={Users} tone="azure" hint={`${d.analysts} fraud analyst(s)`} />
            <StatCard label="Simulated wallets" value={d.wallets} icon={Wallet} />
            <StatCard label="Total transaction volume" value={inr(d.totalVolume)} icon={Banknote} tone="azure" />
            <StatCard label="Suspicious transactions" value={d.suspicious} icon={ShieldAlert} tone="amber" />
            <StatCard label="Blocked transactions" value={d.blocked} icon={Ban} tone="red" />
            <StatCard label="Pending investigations" value={d.pendingInvestigations} icon={Briefcase} />
          </div>
          <div className="grid gap-6 xl:grid-cols-2">
            <Card title="Transaction volume over time"><VolumeChart data={d.analytics.daily} /></Card>
            <Card title="Daily transaction activity"><DailyActivity data={d.analytics.daily} /></Card>
            <Card title="Normal vs suspicious"><NormalVsSuspicious data={d.analytics.daily} /></Card>
            <Card title="Fraud detection trend"><FraudTrend data={d.analytics.daily} /></Card>
            <Card title="Fraud risk distribution"><RiskDistribution data={d.analytics.riskDistribution} /></Card>
            <Card title="Transaction amount distribution (INR)"><AmountDistribution data={d.analytics.amountDistribution} /></Card>
          </div>
        </div>)}</Loadable>
    </>
  );
}
