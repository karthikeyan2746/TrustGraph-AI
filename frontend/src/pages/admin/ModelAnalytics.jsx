import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import useApi from '../../hooks/useApi.js';
import { Badge, Card, Loadable, PageHeader, StatCard } from '../../components/ui.jsx';
import { Cpu, Gauge, Target, Percent } from 'lucide-react';
import { dt, humanize, num, pct } from '../../utils/format.js';

export default function ModelAnalytics() {
  const state = useApi('/api/admin/model-performance');
  return (
    <>
      <PageHeader title="ML model analytics" subtitle="XGBoost classifier + Isolation Forest, trained on synthetic data" />
      <Loadable state={state}>{(d) => {
        const m = d.service?.metrics; const cm = m?.confusion_matrix;
        return (
          <div className="space-y-6">
            <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 p-3 text-sm text-amber-100">{d.disclaimer}</div>
            {!d.available || !m ? <Card title="Model service"><p className="text-sm text-slate-300">The AI service is unreachable or has no metrics. While it is down, transfers follow the configured safety policy.</p></Card> : (<>
              <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
                <StatCard label="Accuracy" value={pct(m.accuracy)} icon={Target} /><StatCard label="Precision / Recall" value={`${pct(m.precision, 0)} / ${pct(m.recall, 0)}`} icon={Gauge} tone="azure" />
                <StatCard label="F1-score" value={num(m.f1, 3)} icon={Cpu} tone="azure" hint={`ROC-AUC ${num(m.roc_auc, 4)}`} /><StatCard label="False-positive rate" value={pct(m.false_positive_rate, 2)} icon={Percent} tone="amber" />
              </div>
              <div className="grid gap-6 lg:grid-cols-2">
                <Card title="Confusion matrix (held-out customers)"><div className="grid max-w-sm grid-cols-2 gap-2 text-center">
                  {[['True negative', cm.tn, 'bg-emerald-500/15'], ['False positive', cm.fp, 'bg-amber-500/15'], ['False negative', cm.fn, 'bg-red-500/15'], ['True positive', cm.tp, 'bg-emerald-500/15']].map(([l, v, c]) => <div key={l} className={`rounded-lg p-4 ${c}`}><p className="text-2xl font-semibold text-white">{v}</p><p className="text-xs text-slate-400">{l}</p></div>)}</div>
                  <p className="mt-3 text-xs text-slate-500">{m.train_rows} training rows - {m.test_rows} test rows - trained {dt(m.trained_at)}</p></Card>
                <Card title="Live decisions by model status"><div style={{ height: 220 }}><ResponsiveContainer width="100%" height="100%"><BarChart data={d.liveDecisions}><CartesianGrid stroke="#1c2b48" vertical={false} /><XAxis dataKey="modelStatus" stroke="#64748b" fontSize={11} /><YAxis stroke="#64748b" fontSize={11} allowDecimals={false} />
                  <Tooltip contentStyle={{ background: '#0f192e', border: '1px solid #1c2b48' }} /><Bar dataKey="count" fill="#14b8a6" radius={[3, 3, 0, 0]} /></BarChart></ResponsiveContainer></div>
                  <p className="mt-2 text-xs text-slate-500">SEEDED = demo history, ML_BACKED = live model, FALLBACK_RULES / UNAVAILABLE = degraded modes.</p></Card>
              </div>
              <Card title="Service"><p className="text-sm">Model <b>{d.service.model_version}</b> <Badge tone={d.service.model_status === 'ML_BACKED' ? 'green' : 'amber'}>{humanize(d.service.model_status)}</Badge></p></Card></>)}
          </div>);
      }}</Loadable>
    </>
  );
}
