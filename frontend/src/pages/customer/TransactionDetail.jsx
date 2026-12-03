import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Flag, Printer } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, Loadable, PageHeader, RiskBadge, SimBanner, StatusBadge } from '../../components/ui.jsx';
import StepUpForm from '../../components/StepUpForm.jsx';
import { dt, inr } from '../../utils/format.js';

export default function TransactionDetail() {
  const { id } = useParams();
  const toast = useToast();
  const state = useApi(`/api/transactions/${id}/receipt`);
  const [report, setReport] = useState(false);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);

  const submitReport = async () => {
    if (!reason.trim()) { toast.error('Please describe why this looks suspicious'); return; }
    setBusy(true);
    try { await api.post('/api/security/report-transaction', { transactionId: Number(id), reason: reason.trim() }); toast.success('Report submitted. Thank you.'); setReport(false); setReason(''); }
    catch (err) { toast.error(errMsg(err)); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader title="Transaction details" subtitle="Receipt for a simulated transfer" actions={<><button className="btn-secondary" onClick={() => window.print()}><Printer size={16} />Print</button><Link className="btn-secondary" to={`/transactions/${id}/risk`}>Risk analysis</Link></>} />
      <Loadable state={state}>{({ transaction: t, ledger, notice }) => (
        <div className="grid gap-6 lg:grid-cols-3">
          <Card title={t.reference} className="lg:col-span-2" action={<StatusBadge status={t.status} />}>
            <p className="text-4xl font-semibold text-white">{inr(t.amount)}</p>
            <dl className="mt-5 grid gap-4 text-sm sm:grid-cols-2">
              <div><dt className="text-slate-400">{t.direction === 'OUTGOING' ? 'Paid to' : 'Received from'}</dt><dd className="text-slate-100">{t.counterparty} <span className="font-mono text-xs text-slate-500">{t.counterpartyMasked}</span></dd></div>
              <div><dt className="text-slate-400">Created</dt><dd>{dt(t.createdAt)}</dd></div><div><dt className="text-slate-400">Completed</dt><dd>{dt(t.completedAt)}</dd></div>
              <div><dt className="text-slate-400">Note</dt><dd>{t.note || '-'}</dd></div>
              {t.direction === 'OUTGOING' && <div><dt className="text-slate-400">Fraud risk</dt><dd className="flex items-center gap-2"><RiskBadge level={t.riskLevel} />{t.riskScore != null && <span>{Number(t.riskScore).toFixed(0)}/100</span>}</dd></div>}
            </dl>
            <p className="mt-5 rounded-lg bg-ink-850 p-3 text-sm text-slate-300">{t.message}</p>
            {t.status === 'STEP_UP_REQUIRED' && <div className="mt-4"><StepUpForm tx={t} onDone={() => state.reload()} /></div>}
            <div className="mt-5 border-t border-ink-700 pt-4"><p className="mb-2 text-xs uppercase tracking-wide text-slate-400">Ledger</p>
              {ledger.length === 0 ? <p className="text-sm text-slate-500">No ledger entries - no money moved for this transaction.</p> :
                ledger.map((e) => <div key={e.id} className="flex items-center justify-between py-1 text-sm"><Badge tone={e.type === 'CREDIT' ? 'green' : 'blue'}>{e.type}</Badge><span>{inr(e.amount)}</span><span className="text-slate-400">balance {inr(e.balanceAfter)}</span></div>)}</div>
            <p className="mt-4 text-xs text-slate-500">{notice}</p>
          </Card>
          <div className="space-y-4">
            <SimBanner />
            {t.direction === 'OUTGOING' && <Card title="Something wrong?"><p className="mb-3 text-sm text-slate-400">If you did not authorise this transfer or suspect fraud, tell us. Reports improve beneficiary risk intelligence.</p><button className="btn-secondary w-full" onClick={() => setReport(true)}><Flag size={16} />Report as suspicious</button></Card>}
          </div>
        </div>)}</Loadable>
      <ConfirmDialog open={report} title="Report suspicious transaction" confirmLabel="Submit report" busy={busy} onConfirm={submitReport} onClose={() => setReport(false)} message="Describe what looks wrong. An analyst may follow up.">
        <textarea className="input mt-3 h-24" maxLength={300} value={reason} onChange={(e) => setReason(e.target.value)} aria-label="Reason" /></ConfirmDialog>
    </>
  );
}
