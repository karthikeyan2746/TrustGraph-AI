import { useEffect } from 'react';
import { Activity, Cpu, Database, Network, RefreshCw } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { Badge, Card, Loadable, PageHeader, StatCard } from '../../components/ui.jsx';
import { dt, humanize } from '../../utils/format.js';

const tone = (s) => (s === 'UP' || s === 'ML_BACKED' ? 'green' : s === 'DEGRADED' || s === 'FALLBACK_RULES' ? 'amber' : 'red');
export default function SystemMonitoring() {
  const state = useApi('/api/admin/system-health');
  useEffect(() => { const t = setInterval(state.reload, 20000); return () => clearInterval(t); }, [state.reload]);
  return (
    <>
      <PageHeader title="System monitoring" subtitle="Live health of the backend, database and AI service (auto-refresh 20s)" actions={<button className="btn-secondary" onClick={state.reload}><RefreshCw size={16} />Refresh</button>} />
      <Loadable state={state}>{(h) => (
        <div className="space-y-6">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="MySQL database" value={h.database} icon={Database} tone={h.database === 'UP' ? 'brand' : 'red'} />
            <StatCard label="AI service" value={h.aiService} icon={Cpu} tone={h.aiService === 'UP' ? 'brand' : 'red'} hint={h.modelVersion} />
            <StatCard label="Graph analysis" value={h.graphAnalysis} icon={Network} tone={h.graphAnalysis === 'UP' ? 'brand' : 'amber'} />
            <StatCard label="Uptime" value={`${Math.floor(h.uptimeSeconds / 60)} min`} icon={Activity} tone="azure" />
          </div>
          <div className="grid gap-6 lg:grid-cols-2">
            <Card title="Component status"><ul className="space-y-3 text-sm">
              {[['Database', h.database], ['AI scoring service', h.aiService], ['Fraud model', h.modelStatus], ['Graph analytics', h.graphAnalysis]].map(([l, s]) => <li key={l} className="flex justify-between"><span>{l}</span><Badge tone={tone(s)}>{humanize(s)}</Badge></li>)}</ul>
              {h.modelStatus !== 'ML_BACKED' && <p className="mt-4 rounded-lg bg-amber-500/10 p-3 text-xs text-amber-100">The fraud model is not fully available. Transfers follow the configured safety policy (never silently allowed).</p>}</Card>
            <Card title="JVM"><p className="text-sm text-slate-300">Heap used <b className="text-white">{h.jvmUsedMb} MB</b> of {h.jvmMaxMb} MB</p><div className="mt-2 h-2 rounded-full bg-ink-700"><div className="h-full rounded-full bg-azure-500" style={{ width: `${Math.min(100, (h.jvmUsedMb / h.jvmMaxMb) * 100)}%` }} /></div><p className="mt-3 text-xs text-slate-500">Checked {dt(h.checkedAt)}</p></Card>
          </div>
        </div>)}</Loadable>
    </>
  );
}
