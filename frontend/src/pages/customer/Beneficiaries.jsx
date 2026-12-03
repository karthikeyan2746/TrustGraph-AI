import { useState } from 'react';
import { Loader2, Plus, Trash2, UserPlus, AlertTriangle } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errFields, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, EmptyState, Field, Loadable, Modal, PageHeader, RiskBadge } from '../../components/ui.jsx';
import NetworkGraph from '../../components/NetworkGraph.jsx';
import { dt } from '../../utils/format.js';

export default function Beneficiaries() {
  const toast = useToast();
  const list = useApi('/api/beneficiaries');
  const graph = useApi('/api/beneficiaries/graph');
  const [form, setForm] = useState({ accountNumber: '', nickname: '' });
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const [del, setDel] = useState(null);
  const [view, setView] = useState(null);
  const [sel, setSel] = useState(null);

  const add = async (e) => {
    e.preventDefault();
    const v = {};
    if (!/^TG[0-9]{10}$/.test(form.accountNumber)) v.accountNumber = 'Format: TG followed by 10 digits';
    if (!/^[\p{L}0-9 .'_-]{1,60}$/u.test(form.nickname)) v.nickname = '1-60 letters, digits or . \' _ -';
    setErrors(v); if (Object.keys(v).length) return;
    setBusy(true);
    try { const b = await api.post('/api/beneficiaries', form); toast.success(`Added ${b.nickname}`); if (b.warnings.length) toast.info(b.warnings[0]); setForm({ accountNumber: '', nickname: '' }); list.reload(); graph.reload(); }
    catch (err) { setErrors({ ...errFields(err), form: errMsg(err) }); }
    finally { setBusy(false); }
  };
  const remove = async () => {
    setBusy(true);
    try { await api.del(`/api/beneficiaries/${del.id}`); toast.success('Beneficiary removed'); setDel(null); list.reload(); graph.reload(); } catch (err) { toast.error(errMsg(err)); } finally { setBusy(false); }
  };

  return (
    <>
      <PageHeader title="Beneficiaries" subtitle="Saved payees with TrustGraph risk intelligence" />
      <div className="grid gap-6 xl:grid-cols-3">
        <div className="space-y-6 xl:col-span-2">
          <Loadable state={list} empty={Object.assign((d) => d.length === 0, { element: <EmptyState title="No beneficiaries yet" hint="Add a payee using their TG account number. Try TG1000000002 (Bob) in the demo." icon={UserPlus} /> })}>
            {(rows) => <div className="grid gap-4 md:grid-cols-2">{rows.map((b) => (
              <div key={b.id} className="card p-4">
                <div className="flex items-start justify-between gap-2"><div><p className="font-medium text-white">{b.nickname}</p><p className="text-xs text-slate-400">{b.displayName} - <span className="font-mono">{b.accountMasked}</span></p></div><RiskBadge level={b.riskLevel} /></div>
                {b.warnings.map((w) => <p key={w} className="mt-3 flex gap-2 rounded-lg bg-amber-500/10 p-2 text-xs text-amber-200"><AlertTriangle size={14} className="mt-0.5 shrink-0" />{w}</p>)}
                <div className="mt-3 flex items-center justify-between text-xs text-slate-500"><span>Added {dt(b.createdAt)}</span><span className="flex gap-1"><button className="btn-ghost px-2 py-1" onClick={() => setView(b)}>Details</button><button className="btn-ghost px-2 py-1 text-red-300" onClick={() => setDel(b)} aria-label={`Remove ${b.nickname}`}><Trash2 size={14} /></button></span></div>
              </div>))}</div>}
          </Loadable>
          <Card title="Your transfer network">
            <Loadable state={graph}>{(g) => <><NetworkGraph graph={g} height={380} selectedId={sel?.id} onSelect={setSel} />
              {sel && <p className="mt-3 text-sm text-slate-300"><b>{sel.label}</b> ({sel.masked}) - risk level <RiskBadge level={sel.level} /></p>}</>}</Loadable>
          </Card>
        </div>
        <Card title="Add beneficiary">
          <form onSubmit={add} className="space-y-3" noValidate>
            <Field label="Account number" error={errors.accountNumber}><input className="input font-mono" placeholder="TG1000000002" value={form.accountNumber} onChange={(e) => setForm({ ...form, accountNumber: e.target.value.trim().toUpperCase() })} maxLength={12} /></Field>
            <Field label="Nickname" error={errors.nickname}><input className="input" value={form.nickname} onChange={(e) => setForm({ ...form, nickname: e.target.value })} maxLength={60} /></Field>
            {errors.form && <p className="text-sm text-red-400" role="alert">{errors.form}</p>}
            <button className="btn-primary w-full" disabled={busy}>{busy ? <Loader2 className="animate-spin" size={16} /> : <Plus size={16} />}Add beneficiary</button>
            <p className="text-xs text-slate-500">New beneficiaries trigger extra verification for larger transfers during their first 24 hours.</p>
          </form>
        </Card>
      </div>
      <ConfirmDialog open={!!del} title="Remove beneficiary?" message={`Remove ${del?.nickname}? You can add them again later.`} confirmLabel="Remove" danger busy={busy} onConfirm={remove} onClose={() => setDel(null)} />
      <Modal open={!!view} title={view?.nickname || ''} onClose={() => setView(null)}>
        {view && <dl className="space-y-3 text-sm"><div className="flex justify-between"><dt className="text-slate-400">Account holder</dt><dd>{view.displayName}</dd></div><div className="flex justify-between"><dt className="text-slate-400">Account</dt><dd className="font-mono">{view.accountMasked}</dd></div>
          <div className="flex justify-between"><dt className="text-slate-400">Risk level</dt><dd><RiskBadge level={view.riskLevel} /></dd></div><div className="flex justify-between"><dt className="text-slate-400">Added</dt><dd>{dt(view.createdAt)}</dd></div>
          {view.newlyAdded && <Badge tone="amber">Newly added (under 24h)</Badge>}{view.warnings.map((w) => <p key={w} className="text-amber-200">{w}</p>)}</dl>}
      </Modal>
    </>
  );
}
