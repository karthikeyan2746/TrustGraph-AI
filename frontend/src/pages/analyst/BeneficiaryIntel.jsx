import { useMemo, useState } from 'react';
import { Flag, Search } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, Loadable, Modal, PageHeader, Pagination, RiskBadge, RiskMeter, Table } from '../../components/ui.jsx';
import { humanize } from '../../utils/format.js';

const LEVELS = ['TRUSTED', 'NORMAL', 'ELEVATED_RISK', 'SUSPICIOUS', 'BLOCKED'];
export default function BeneficiaryIntel() {
  const state = useApi('/api/analyst/beneficiaries');
  const toast = useToast();
  const [level, setLevel] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [view, setView] = useState(null);
  const [flag, setFlag] = useState(null);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const rows = useMemo(() => (state.data || []).filter((r) => (!level || r.level === level) && (!q || r.account.toLowerCase().includes(q.toLowerCase()) || r.masked.includes(q))), [state.data, level, q]);
  const pageRows = rows.slice(page * 10, page * 10 + 10);
  const doFlag = async () => {
    if (!reason.trim()) { toast.error('A reason is required'); return; }
    setBusy(true);
    try { await api.post(`/api/analyst/beneficiaries/${flag.walletRef}/flag`, { reason: reason.trim() }); toast.success('Flagged'); setFlag(null); setReason(''); state.reload(); } catch (e) { toast.error(errMsg(e)); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader title="Beneficiary intelligence" subtitle="Risk profiles of all receiving accounts" />
      <Card>
        <div className="mb-4 flex flex-wrap gap-3">
          <div className="relative min-w-[14rem] flex-1"><Search size={16} className="absolute left-3 top-2.5 text-slate-500" /><input className="input pl-9" placeholder="Filter by anonymised or masked account" value={q} onChange={(e) => { setPage(0); setQ(e.target.value); }} aria-label="Filter accounts" /></div>
          <select className="input w-48" value={level} onChange={(e) => { setPage(0); setLevel(e.target.value); }} aria-label="Risk level"><option value="">All levels</option>{LEVELS.map((l) => <option key={l} value={l}>{humanize(l)}</option>)}</select>
        </div>
        <Loadable state={state}>{() => (<>
          <Table rows={pageRows} rowKey="walletRef" onRow={setView} columns={[
            { key: 'account', title: 'Account', render: (r) => <span className="font-mono text-xs">{r.account} <span className="text-slate-500">{r.masked}</span></span> },
            { key: 'level', title: 'Level', render: (r) => <RiskBadge level={r.level} /> }, { key: 'score', title: 'Score', render: (r) => <RiskMeter score={r.score} /> },
            { key: 'in', title: 'In / Out', render: (r) => `${r.incoming} / ${r.outgoing}` }, { key: 'susp', title: 'Suspicious', render: (r) => r.suspiciousCount }, { key: 'rep', title: 'Reports', render: (r) => r.fraudReports },
            { key: 'f', title: '', render: (r) => <span className="flex gap-1">{r.flagged && <Badge tone="orange">Flagged</Badge>}{r.blocked && <Badge tone="red">Blocked</Badge>}</span> },
            { key: 'a', title: '', render: (r) => <button className="btn-secondary px-2 py-1 text-xs" onClick={(e) => { e.stopPropagation(); setFlag(r); }}><Flag size={12} />Flag</button> }]} />
          <Pagination page={page} totalPages={Math.ceil(rows.length / 10)} totalElements={rows.length} onPage={setPage} /></>)}</Loadable>
      </Card>
      <Modal open={!!view} title={view?.account || ''} onClose={() => setView(null)}>{view && <div className="space-y-3 text-sm"><RiskBadge level={view.level} /><p>Profile score <b>{view.score}</b> - graph risk <b>{view.graphRisk}</b> - account age {view.accountAgeDays} days</p>
        <ul className="list-disc pl-5 text-slate-300">{view.factors.map((f) => <li key={f}>{f}</li>)}{view.factors.length === 0 && <li>No risk factors recorded.</li>}</ul></div>}</Modal>
      <ConfirmDialog open={!!flag} title="Flag beneficiary" confirmLabel="Flag" busy={busy} onConfirm={doFlag} onClose={() => setFlag(null)} message="This raises the account to SUSPICIOUS and is recorded in the audit log.">
        <textarea className="input mt-3 h-20" maxLength={250} placeholder="Reason (required)" value={reason} onChange={(e) => setReason(e.target.value)} aria-label="Reason" /></ConfirmDialog>
    </>
  );
}
