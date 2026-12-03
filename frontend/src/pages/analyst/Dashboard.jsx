import { Link } from 'react-router-dom';
import { Ban, Briefcase, Gauge, ShieldAlert } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Card, Loadable, PageHeader, StatCard } from '../../components/ui.jsx';
import { FraudTrend, NormalVsSuspicious, RiskDistribution, VolumeChart } from '../../components/Charts.jsx';
import { inr } from '../../utils/format.js';

export default function AnalystDashboard() {
  const state = useApi('/api/analyst/overview', { days: 30 });
  return (
    <>
      <PageHeader title="Fraud overview" subtitle="Last 30 days of analysed transactions" actions={<Link to="/analyst/investigation" className="btn-primary"><Briefcase size={16} />Open investigation queue</Link>} />
      <Loadable state={state}>{(d) => (
        <div className="space-y-6">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Transactions analysed" value={d.totals.analysed} icon={Gauge} tone="azure" hint={`${inr(d.totals.volume)} completed volume`} />
            <StatCard label="Suspicious" value={d.totals.suspicious} icon={ShieldAlert} tone="amber" hint="non-ALLOW decisions" />
            <StatCard label="Blocked" value={d.totals.blocked} icon={Ban} tone="red" />
            <StatCard label="Awaiting review" value={d.totals.pendingReview} icon={Briefcase} tone="brand" hint="open cases" />
          </div>
          <div className="grid gap-6 xl:grid-cols-2">
            <Card title="Normal vs suspicious transactions"><NormalVsSuspicious data={d.daily} /></Card>
            <Card title="Fraud detection trend (suspicious rate)"><FraudTrend data={d.daily} /></Card>
            <Card title="Risk distribution"><RiskDistribution data={d.riskDistribution} /></Card>
            <Card title="Transaction volume over time"><VolumeChart data={d.daily} /></Card>
          </div>
        </div>)}</Loadable>
    </>
  );
}
