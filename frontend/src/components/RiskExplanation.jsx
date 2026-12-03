import { AlertOctagon, CheckCircle2, ShieldAlert, ShieldCheck, Info } from 'lucide-react';
import { RiskBadge, RiskMeter, StatusBadge, Badge } from './ui.jsx';
import { humanize, num } from '../utils/format.js';

const ICON = { ALLOW: <ShieldCheck className="text-emerald-400" size={22} />, STEP_UP_REQUIRED: <ShieldAlert className="text-amber-400" size={22} />, REVIEW_PENDING: <ShieldAlert className="text-orange-400" size={22} />, BLOCKED: <AlertOctagon className="text-red-400" size={22} /> };

/** Customer-facing explanation: score, level, decision, plain-language indicators. */
export function CustomerRiskExplanation({ risk }) {
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-4">
        {ICON[risk.decision]}
        <div><p className="text-xs uppercase tracking-wide text-slate-400">Fraud risk score</p><p className="text-3xl font-semibold text-white">{num(risk.score, 0)}<span className="text-base text-slate-500"> / 100</span></p></div>
        <RiskBadge level={risk.level} /><StatusBadge status={risk.decision} />
        <div className="ml-auto"><RiskMeter score={risk.score} /></div>
      </div>
      <div>
        <p className="label">Why TrustGraph AI flagged this</p>
        {risk.indicators.length === 0 ? <p className="flex items-center gap-2 text-sm text-slate-300"><CheckCircle2 size={16} className="text-emerald-400" />No unusual behaviour detected.</p>
          : <ul className="space-y-1.5">{risk.indicators.map((i) => <li key={i} className="flex items-start gap-2 text-sm text-slate-200"><span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-amber-400" />{i}</li>)}</ul>}
      </div>
      <p className="rounded-lg bg-ink-850 p-3 text-sm text-slate-300"><b className="text-white">Recommended action:</b> {risk.recommendation}</p>
      <p className="flex items-start gap-2 text-xs text-slate-500"><Info size={14} className="mt-0.5 shrink-0" />{risk.notice}{risk.modelStatus !== 'ML_BACKED' && ` Decision source: ${humanize(risk.modelStatus)}.`}</p>
    </div>
  );
}

/** Analyst-facing explanation: hybrid score breakdown, feature contributions and raw feature vector. */
export function AnalystRiskExplanation({ analysis }) {
  if (!analysis) return <p className="text-sm text-slate-400">No analysis recorded.</p>;
  const comps = [['ML risk (x0.65)', analysis.mlRisk], ['Rule risk (x0.20)', analysis.ruleRisk], ['Graph risk (x0.15)', analysis.graphRisk]];
  const maxC = Math.max(0.01, ...analysis.contributions.map((c) => Math.abs(c.contribution)));
  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center gap-3">
        <p className="text-4xl font-semibold text-white">{num(analysis.finalScore, 1)}<span className="text-lg text-slate-500">/100</span></p>
        <RiskBadge level={analysis.riskLevel} /><StatusBadge status={analysis.decision} />
        <Badge tone={analysis.modelStatus === 'ML_BACKED' ? 'green' : 'amber'}>{humanize(analysis.modelStatus)}</Badge>
        <span className="text-xs text-slate-500">model {analysis.modelVersion || 'n/a'} | thresholds {analysis.thresholds}</span>
      </div>
      <p className="text-xs text-slate-500">{analysis.formula}. AI suggested: {analysis.aiRecommendedAction || 'n/a'} (backend recomputed the authoritative decision).</p>
      <div className="grid gap-3 sm:grid-cols-3">
        {comps.map(([l, v]) => <div key={l} className="rounded-lg bg-ink-850 p-3"><p className="text-xs text-slate-400">{l}</p><p className="text-xl font-semibold text-white">{num(v, 1)}</p><RiskMeter score={v} /></div>)}
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        <div className="rounded-lg bg-ink-850 p-3 text-sm"><span className="text-slate-400">Fraud probability (XGBoost): </span><b className="text-white">{num(analysis.fraudProbability * 100, 1)}%</b></div>
        <div className="rounded-lg bg-ink-850 p-3 text-sm"><span className="text-slate-400">Anomaly score (Isolation Forest): </span><b className="text-white">{num(analysis.anomalyScore, 2)}</b></div>
      </div>
      <div><p className="label">Detected risk indicators</p>
        <ul className="space-y-1">{analysis.indicators.map((i) => <li key={i} className="flex items-start gap-2 text-sm"><span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-orange-400" />{i}</li>)}{analysis.indicators.length === 0 && <li className="text-sm text-slate-400">None</li>}</ul></div>
      {analysis.contributions.length > 0 && <div><p className="label">Top feature contributions (SHAP log-odds)</p>
        <div className="space-y-1.5">{analysis.contributions.map((c) => (
          <div key={c.feature} className="flex items-center gap-3 text-xs"><span className="w-44 truncate text-slate-300">{c.feature}</span>
            <div className="h-2 flex-1 rounded-full bg-ink-700"><div className="h-full rounded-full bg-orange-400" style={{ width: `${(Math.abs(c.contribution) / maxC) * 100}%` }} /></div>
            <span className="w-24 text-right tabular-nums text-slate-400">+{c.contribution} (v={Number(c.value).toFixed(2)})</span></div>))}</div></div>}
      <details className="text-sm"><summary className="cursor-pointer text-slate-400 hover:text-slate-200">Raw feature vector</summary>
        <pre className="mt-2 overflow-x-auto rounded-lg bg-ink-950 p-3 text-xs text-slate-300">{JSON.stringify(analysis.features, null, 2)}</pre></details>
    </div>
  );
}
