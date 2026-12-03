import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowUpRight, Check, ClipboardCheck, Flag, Loader2, MessageSquarePlus, X } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, Loadable, PageHeader, RiskBadge, StatusBadge, Table } from '../../components/ui.jsx';
import { AnalystRiskExplanation } from '../../components/RiskExplanation.jsx';
import { CaseStatusBadge } from '../../components/CaseList.jsx';
import { dt, humanize, inr } from '../../utils/format.js';

export default function CaseDetail() {
  const { id } = useParams();
  const toast = useToast();
  const state = useApi(`/api/analyst/cases/${id}`);
  const [dlg, setDlg] = useState(null);   // approve | reject | escalate | flag
  const [text, setText] = useState('');
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);

  const run = async (fn, ok) => { setBusy(true); try { await fn(); toast.success(ok); setDlg(null); setText(''); state.reload(); } catch (e) { toast.error(errMsg(e)); } finally { setBusy(false); } };
  const act = (d) => {
    const base = `/api/analyst/cases/${id}`;
    if (dlg === 'approve') return run(() => api.post(`${base}/approve`, { note: text || null }), 'Approved - settlement re-validated');
    if (dlg === 'reject') return run(() => api.post(`${base}/reject`, { note: text || null }), 'Case rejected - no money moved');
    if (dlg === 'escalate') return run(() => api.post(`${base}/escalate`, { note: text || null }), 'Case escalated');
    if (dlg === 'flag') { if (!text.trim()) { toast.error('A reason is required'); return Promise.resolve(); } return run(() => api.post(`/api/analyst/beneficiaries/${d.recipientProfile.walletRef}/flag`, { reason: text.trim() }), 'Beneficiary flagged'); }
    return Promise.resolve();
  };
  const addNote = async (e) => { e.preventDefault(); if (!note.trim()) return; await run(() => api.post(`/api/analyst/cases/${id}/notes`, { text: note.trim() }), 'Note added'); setNote(''); };
  const TITLES = { approve: 'Approve transfer', reject: 'Reject transfer', escalate: 'Escalate case', flag: 'Flag beneficiary' };
  const MSG = { approve: 'Approving triggers a fresh authorisation and balance check. Money moves only if every check still passes.', reject: 'Rejecting cancels the transfer. The wallet ledger is not changed.', escalate: 'Mark this case for senior review.', flag: 'Flagging raises the recipient to SUSPICIOUS and feeds graph analysis.' };

  return (
    <Loadable state={state}>{(d) => {
      const active = ['OPEN', 'IN_REVIEW', 'ESCALATED'].includes(d.status);
      return (<>
        <PageHeader title={`Case #${d.id} - ${d.reference}`} subtitle={`Transaction ${humanize(d.transactionStatus)} - ${dt(d.transactionAt)}`}
          actions={<Link className="btn-secondary" to="/analyst/investigation">Back to queue</Link>} />
        <div className="grid gap-6 xl:grid-cols-3">
          <div className="space-y-6 xl:col-span-2">
            <Card title="Transaction" action={<span className="flex gap-2"><CaseStatusBadge status={d.status} /><StatusBadge status={d.transactionStatus} />{d.escalated && <Badge tone="red">Escalated</Badge>}</span>}>
              <div className="grid gap-4 text-sm sm:grid-cols-4"><div><p className="text-slate-400">Amount</p><p className="text-xl font-semibold text-white">{inr(d.amount)}</p></div>
                <div><p className="text-slate-400">Customer account</p><p className="font-mono">{d.customerAccount}</p><p className="font-mono text-xs text-slate-500">{d.customerMasked}</p></div>
                <div><p className="text-slate-400">Recipient account</p><p className="font-mono">{d.recipientAccount}</p><p className="font-mono text-xs text-slate-500">{d.recipientMasked}</p></div>
                <div><p className="text-slate-400">Risk</p><RiskBadge level={d.riskLevel} /></div></div>
              {d.resolution && <p className="mt-4 rounded-lg bg-ink-850 p-3 text-sm text-slate-300"><b>Resolution:</b> {d.resolution}</p>}
            </Card>
            <Card title="AI risk analysis"><AnalystRiskExplanation analysis={d.analysis} /></Card>
            <Card title="Related activity (recipient account)"><Table rows={d.relatedActivity} rowKey="reference" empty={<p className="py-6 text-center text-sm text-slate-500">No other activity.</p>} columns={[
              { key: 'reference', title: 'Reference', render: (r) => <span className="font-mono text-xs">{r.reference}</span> }, { key: 'direction', title: 'Direction' }, { key: 'counterparty', title: 'Counterparty', render: (r) => <span className="font-mono text-xs">{r.counterparty}</span> },
              { key: 'amount', title: 'Amount', render: (r) => inr(r.amount) }, { key: 'status', title: 'Status', render: (r) => <StatusBadge status={r.status} /> }, { key: 'riskLevel', title: 'Risk', render: (r) => <RiskBadge level={r.riskLevel} /> }, { key: 'createdAt', title: 'When', render: (r) => dt(r.createdAt) }]} /></Card>
          </div>
          <div className="space-y-6">
            <Card title="Analyst actions">
              <div className="grid gap-2">
                <button className="btn-primary" disabled={!active} onClick={() => setDlg('approve')}><Check size={16} />Approve transfer</button>
                <button className="btn-danger" disabled={!active} onClick={() => setDlg('reject')}><X size={16} />Reject transfer</button>
                <button className="btn-secondary" disabled={!active} onClick={() => setDlg('escalate')}><ArrowUpRight size={16} />Escalate</button>
                <button className="btn-secondary" disabled={d.investigated} onClick={() => run(() => api.post(`/api/analyst/cases/${id}/investigated`), 'Marked as investigated')}><ClipboardCheck size={16} />Mark investigated</button>
                <button className="btn-secondary" onClick={() => setDlg('flag')}><Flag size={16} />Flag beneficiary</button>
              </div>
              {!active && <p className="mt-3 text-xs text-slate-500">This case is resolved; decision actions are disabled.</p>}
            </Card>
            <Card title="Recipient intelligence">
              {d.recipientProfile.level ? <dl className="space-y-2 text-sm">
                <div className="flex justify-between"><dt className="text-slate-400">Level</dt><dd><RiskBadge level={d.recipientProfile.level} /></dd></div>
                <div className="flex justify-between"><dt className="text-slate-400">Score</dt><dd>{d.recipientProfile.score}</dd></div>
                <div className="flex justify-between"><dt className="text-slate-400">Account age</dt><dd>{d.recipientProfile.accountAgeDays} d</dd></div>
                <div className="flex justify-between"><dt className="text-slate-400">In / out</dt><dd>{d.recipientProfile.incoming} / {d.recipientProfile.outgoing}</dd></div>
                <div className="flex justify-between"><dt className="text-slate-400">Suspicious / reports</dt><dd>{d.recipientProfile.suspiciousCount} / {d.recipientProfile.fraudReports}</dd></div>
                {d.recipientProfile.flagged && <p className="text-orange-300">Flagged: {d.recipientProfile.flagReason}</p>}
                <ul className="list-disc pl-5 text-xs text-slate-400">{(d.recipientProfile.factors || []).map((f) => <li key={f}>{f}</li>)}</ul></dl> : <p className="text-sm text-slate-400">No profile yet.</p>}
            </Card>
            <Card title="Graph indicators">
              <p className="text-sm">Recipient graph risk: <b className="text-white">{Number(d.graphIndicators.recipientGraphRisk).toFixed(0)}</b>/100</p>
              <ul className="mt-2 list-disc pl-5 text-xs text-slate-300">{d.graphIndicators.reasons.map((r) => <li key={r}>{r}</li>)}</ul>
              <div className="mt-2 flex flex-wrap gap-1">{d.graphIndicators.patterns.map((p, i) => <Badge key={i} tone="orange">{humanize(p.type)} ({p.size})</Badge>)}</div>
              <p className="mt-3 text-xs text-slate-500">Sender: {d.sender.completedTransfers} completed transfers, {d.sender.priorSuspicious} prior suspicious, account {d.sender.accountAgeDays} days old.</p>
            </Card>
            <Card title="Investigation notes">
              <ul className="mb-3 space-y-3">{d.notes.map((n) => <li key={n.id} className="rounded-lg bg-ink-850 p-3 text-sm"><p>{n.text}</p><p className="mt-1 text-xs text-slate-500">{n.author} - {dt(n.createdAt)}</p></li>)}{d.notes.length === 0 && <li className="text-sm text-slate-500">No notes yet.</li>}</ul>
              <form onSubmit={addNote} className="space-y-2"><textarea className="input h-20" maxLength={1000} placeholder="Add an investigation note" value={note} onChange={(e) => setNote(e.target.value)} aria-label="Investigation note" />
                <button className="btn-secondary" disabled={busy || !note.trim()}><MessageSquarePlus size={16} />Add note</button></form>
            </Card>
          </div>
        </div>
        <ConfirmDialog open={!!dlg} danger={dlg === 'reject'} title={TITLES[dlg] || ''} message={MSG[dlg]} confirmLabel={TITLES[dlg]} busy={busy} onConfirm={() => act(d)} onClose={() => { setDlg(null); setText(''); }}>
          <textarea className="input mt-3 h-20" maxLength={250} placeholder={dlg === 'flag' ? 'Reason (required)' : 'Note (optional)'} value={text} onChange={(e) => setText(e.target.value)} aria-label="Note" />
        </ConfirmDialog>
      </>);
    }}</Loadable>
  );
}
