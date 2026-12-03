import { useEffect, useState } from 'react';
import { Loader2 } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Card, Field, Loadable, PageHeader } from '../../components/ui.jsx';

export default function RiskConfig() {
  const state = useApi('/api/admin/fraud-configuration');
  const toast = useToast();
  const [f, setF] = useState(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => { if (state.data) setF({ medium: state.data.medium, high: state.data.high, critical: state.data.critical, unavailableAction: state.data.unavailableAction, maxTransferAmount: state.data.maxTransferAmount }); }, [state.data]);
  const m = Number(f?.medium), h = Number(f?.high), c = Number(f?.critical);
  const valid = f && m >= 1 && m < h && h < c && c <= 100;
  const save = async (e) => {
    e.preventDefault(); if (!valid) return; setBusy(true);
    try { await api.put('/api/admin/fraud-configuration', { medium: m, high: h, critical: c, unavailableAction: f.unavailableAction, maxTransferAmount: Number(f.maxTransferAmount) }); toast.success('Configuration saved and audited'); state.reload(); }
    catch (err) { toast.error(errMsg(err)); } finally { setBusy(false); }
  };
  const num = (k) => (e) => setF({ ...f, [k]: e.target.value });
  return (
    <>
      <PageHeader title="Risk configuration" subtitle="Thresholds are validated to stay ordered and non-overlapping. Every change is audited." />
      <Loadable state={state}>{() => f && (
        <div className="grid gap-6 lg:grid-cols-2">
          <Card title="Risk thresholds and policy">
            <form onSubmit={save} className="space-y-4">
              <div className="grid gap-3 sm:grid-cols-3">
                <Field label="Medium from"><input type="number" className="input" min={1} max={98} value={f.medium} onChange={num('medium')} /></Field>
                <Field label="High from"><input type="number" className="input" min={2} max={99} value={f.high} onChange={num('high')} /></Field>
                <Field label="Critical from"><input type="number" className="input" min={3} max={100} value={f.critical} onChange={num('critical')} /></Field>
              </div>
              {!valid && <p className="text-sm text-red-400" role="alert">Thresholds must satisfy 1 &le; medium &lt; high &lt; critical &le; 100.</p>}
              <Field label="When the AI service is unavailable" hint="Safe default is REVIEW_PENDING. ALLOW is intentionally not offered."><select className="input" value={f.unavailableAction} onChange={num('unavailableAction')}><option value="STEP_UP_REQUIRED">Require step-up verification</option><option value="REVIEW_PENDING">Hold for analyst review</option><option value="BLOCKED">Block the transfer</option></select></Field>
              <Field label="Maximum single transfer (INR)"><input type="number" className="input" min={100} value={f.maxTransferAmount} onChange={num('maxTransferAmount')} /></Field>
              <button className="btn-primary" disabled={busy || !valid}>{busy && <Loader2 className="animate-spin" size={16} />}Save configuration</button>
            </form>
          </Card>
          <Card title="Resulting policy">
            <table className="w-full text-sm"><thead><tr><th className="th">Score</th><th className="th">Risk level</th><th className="th">Decision</th></tr></thead><tbody className="divide-y divide-ink-700/60">
              {valid && [[`0 - ${m - 1}`, 'Low', 'ALLOW'], [`${m} - ${h - 1}`, 'Medium', 'STEP_UP_REQUIRED'], [`${h} - ${c - 1}`, 'High', 'REVIEW_PENDING'], [`${c} - 100`, 'Critical', 'BLOCKED']].map((r) => <tr key={r[0]}><td className="td font-mono">{r[0]}</td><td className="td">{r[1]}</td><td className="td">{r[2]}</td></tr>)}</tbody></table>
            <p className="mt-4 text-xs text-slate-500">Final score = 0.65 x ML + 0.20 x rules + 0.15 x graph (all normalised 0-100). Policy rules may raise a decision but never lower it.</p>
          </Card>
        </div>)}</Loadable>
    </>
  );
}
