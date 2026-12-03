import { useState } from 'react';
import { Flag } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, EmptyState, Loadable, PageHeader, RiskBadge } from '../../components/ui.jsx';
import NetworkGraph from '../../components/NetworkGraph.jsx';
import { humanize } from '../../utils/format.js';

export default function Network() {
  const state = useApi('/api/analyst/graph');
  const toast = useToast();
  const [sel, setSel] = useState(null);
  const [flag, setFlag] = useState(false);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const doFlag = async () => {
    if (!reason.trim()) { toast.error('A reason is required'); return; }
    setBusy(true);
    try { await api.post(`/api/analyst/beneficiaries/${sel.details.walletRef}/flag`, { reason: reason.trim() }); toast.success('Account flagged'); setFlag(false); setReason(''); state.reload(); } catch (e) { toast.error(errMsg(e)); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader title="Suspicious account network" subtitle="Graph analytics (NetworkX): circular transfers, fan-in/out, pass-through mule behaviour and flagged-account proximity. Identifiers are anonymised." />
      <Loadable state={state}>{(g) => g.nodes.length === 0 ? <EmptyState title="No transfer network yet" /> : (
        <div className="grid gap-6 xl:grid-cols-3">
          <div className="xl:col-span-2"><NetworkGraph graph={g} selectedId={sel?.id} onSelect={setSel} height={600} /></div>
          <div className="space-y-6">
            <Card title="Selected account">{!sel ? <p className="text-sm text-slate-400">Click a node to inspect its profile and risk signals.</p> : (
              <div className="space-y-3 text-sm"><div className="flex items-center justify-between"><span className="font-mono text-base text-white">{sel.label}</span><RiskBadge level={sel.level} /></div>
                <p className="text-slate-400">Masked account: <span className="font-mono">{sel.masked}</span></p><p>Graph risk: <b className="text-white">{sel.risk}</b>/100</p>
                {sel.details?.profileScore != null && <p className="text-slate-300">Profile score {sel.details.profileScore} - age {sel.details.accountAgeDays}d - in/out {sel.details.incoming}/{sel.details.outgoing} - suspicious {sel.details.suspiciousCount} - reports {sel.details.fraudReports}</p>}
                <ul className="list-disc pl-5 text-xs text-slate-300">{sel.reasons.map((r) => <li key={r}>{r}</li>)}{sel.reasons.length === 0 && <li>No graph risk signals.</li>}</ul>
                {sel.details?.walletRef && <button className="btn-secondary" onClick={() => setFlag(true)}><Flag size={16} />Flag account</button>}</div>)}</Card>
            <Card title={`Detected patterns (${g.patterns.length})`}><ul className="max-h-72 space-y-2 overflow-y-auto text-sm">{g.patterns.map((p, i) => <li key={i} className="rounded-lg bg-ink-850 p-2"><Badge tone="orange">{humanize(p.type)}</Badge><p className="mt-1 font-mono text-xs text-slate-400">{p.accounts.slice(0, 5).join(', ')}{p.accounts.length > 5 ? ' ...' : ''}</p></li>)}{g.patterns.length === 0 && <li className="text-slate-400">No suspicious patterns detected.</li>}</ul></Card>
          </div>
        </div>)}</Loadable>
      <ConfirmDialog open={flag} title="Flag account" confirmLabel="Flag" busy={busy} onConfirm={doFlag} onClose={() => setFlag(false)} message="Flagging marks this account SUSPICIOUS and feeds graph risk for future transfers.">
        <textarea className="input mt-3 h-20" maxLength={250} placeholder="Reason (required)" value={reason} onChange={(e) => setReason(e.target.value)} aria-label="Reason" /></ConfirmDialog>
    </>
  );
}
