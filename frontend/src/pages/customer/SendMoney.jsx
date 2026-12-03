import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, FlaskConical, Loader2, Send } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errCode, errFields, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Card, ConfirmDialog, Field, Loadable, PageHeader, RiskBadge, SimBanner, StatusBadge } from '../../components/ui.jsx';
import { CustomerRiskExplanation } from '../../components/RiskExplanation.jsx';
import StepUpForm from '../../components/StepUpForm.jsx';
import { inr, newIdempotencyKey } from '../../utils/format.js';

const CITIES = ['Coimbatore', 'Chennai', 'Bengaluru', 'Kochi', 'Hyderabad', 'Mumbai', 'Delhi', 'Kolkata', 'Dubai'];

export default function SendMoney() {
  const toast = useToast();
  const bens = useApi('/api/beneficiaries');
  const wallet = useApi('/api/wallet');
  const [f, setF] = useState({ beneficiaryId: '', amount: '', note: '' });
  const [errors, setErrors] = useState({});
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  const [key, setKey] = useState(newIdempotencyKey());
  const [result, setResult] = useState(null);
  const [risk, setRisk] = useState(null);
  const [sim, setSim] = useState({ open: false, device: 'this', location: '' });

  const ben = useMemo(() => (bens.data || []).find((b) => String(b.id) === String(f.beneficiaryId)), [bens.data, f.beneficiaryId]);
  useEffect(() => { if (result?.id) api.get(`/api/transactions/${result.id}/risk`).then(setRisk).catch(() => setRisk(null)); else setRisk(null); }, [result?.id, result?.status]);

  const validate = () => {
    const v = {};
    if (!f.beneficiaryId) v.beneficiaryId = 'Choose a beneficiary';
    const a = Number(f.amount);
    if (!f.amount || !(a >= 1)) v.amount = 'Minimum amount is 1.00';
    else if (!/^\d{1,12}(\.\d{1,2})?$/.test(f.amount)) v.amount = 'Use at most 2 decimal places';
    else if (wallet.data && a > Number(wallet.data.availableBalance)) v.amount = `Exceeds available balance (${inr(wallet.data.availableBalance)})`;
    if (/[<>]/.test(f.note)) v.note = 'Note must not contain < or >';
    return v;
  };
  const review = (e) => { e.preventDefault(); const v = validate(); setErrors(v); if (!Object.keys(v).length) setConfirm(true); };

  const send = async () => {
    setBusy(true); setConfirm(false);
    const headers = {};
    if (sim.device === 'new') headers['X-Device-Id'] = 'sim-' + Math.random().toString(16).slice(2, 12);
    if (sim.location) headers['X-Sim-Location'] = sim.location;
    try {
      const t = await api.post('/api/transactions/transfer', { beneficiaryId: Number(f.beneficiaryId), amount: Number(f.amount).toFixed(2), note: f.note || null, idempotencyKey: key }, { headers });
      setResult(t); setKey(newIdempotencyKey()); wallet.reload();
      if (t.duplicate) toast.info('This request was already processed - showing the original result');
    } catch (err) {
      setErrors({ ...errFields(err), form: errMsg(err) });
      if (errCode(err) === 'INSUFFICIENT_BALANCE') toast.error('Insufficient available balance. No transfer was created.');
    } finally { setBusy(false); }
  };
  const reset = () => { setResult(null); setRisk(null); setF({ beneficiaryId: '', amount: '', note: '' }); setErrors({}); setKey(newIdempotencyKey()); bens.reload(); wallet.reload(); };

  return (
    <>
      <PageHeader title="Send money" subtitle="Every transfer is analysed by TrustGraph AI before it is completed" />
      <div className="mb-4"><SimBanner /></div>
      {result ? (
        <div className="grid gap-6 lg:grid-cols-2">
          <Card title="Transfer result">
            <div className="space-y-4">
              <div className="flex items-center justify-between"><span className="font-mono text-sm">{result.reference}</span><StatusBadge status={result.status} /></div>
              <p className="text-3xl font-semibold text-white">{inr(result.amount)} <span className="text-base font-normal text-slate-400">to {result.counterparty}</span></p>
              <p className={`rounded-lg p-3 text-sm ${result.status === 'COMPLETED' ? 'bg-emerald-500/10 text-emerald-200' : result.status === 'BLOCKED' || result.status === 'FAILED' ? 'bg-red-500/10 text-red-200' : 'bg-amber-500/10 text-amber-100'}`}>{result.message}</p>
              {result.status === 'STEP_UP_REQUIRED' && <StepUpForm tx={result} onDone={(t) => (t ? setResult(t) : api.get(`/api/transactions/${result.id}`).then(setResult))} />}
              <div className="flex flex-wrap gap-2"><button className="btn-primary" onClick={reset}>New transfer</button><Link className="btn-secondary" to={`/transactions/${result.id}`}>Open receipt</Link></div>
            </div>
          </Card>
          <Card title="Why this decision?">{risk ? <CustomerRiskExplanation risk={risk} /> : <p className="text-sm text-slate-400">Loading analysis...</p>}</Card>
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <Card title="Transfer details" className="lg:col-span-2">
            <Loadable state={bens}>{(list) => list.length === 0 ? <p className="text-sm text-slate-400">You need a beneficiary first. <Link className="text-brand-400 underline" to="/beneficiaries">Add one</Link>.</p> : (
              <form onSubmit={review} className="space-y-4" noValidate>
                <Field label="Beneficiary" error={errors.beneficiaryId}>
                  <select className="input" value={f.beneficiaryId} onChange={(e) => setF({ ...f, beneficiaryId: e.target.value })}><option value="">Select a beneficiary...</option>{list.map((b) => <option key={b.id} value={b.id}>{b.nickname} ({b.accountMasked})</option>)}</select>
                </Field>
                {ben && (ben.warnings.length > 0 || ['ELEVATED_RISK', 'SUSPICIOUS'].includes(ben.riskLevel)) && (
                  <div className="rounded-lg border border-orange-500/40 bg-orange-500/10 p-3 text-sm text-orange-100"><p className="mb-1 flex items-center gap-2 font-medium"><AlertTriangle size={16} />Beneficiary warning <RiskBadge level={ben.riskLevel} /></p>{ben.warnings.map((w) => <p key={w}>{w}</p>)}</div>)}
                <Field label="Amount (INR)" error={errors.amount} hint={wallet.data ? `Available: ${inr(wallet.data.availableBalance)}` : ''}><input className="input" inputMode="decimal" placeholder="1000.00" value={f.amount} onChange={(e) => setF({ ...f, amount: e.target.value })} /></Field>
                <Field label="Note (optional)" error={errors.note}><input className="input" maxLength={140} value={f.note} onChange={(e) => setF({ ...f, note: e.target.value })} /></Field>
                {errors.form && <p className="rounded-lg border border-red-500/30 bg-red-500/10 px-3 py-2 text-sm text-red-300" role="alert">{errors.form}</p>}
                <button className="btn-primary" disabled={busy}>{busy ? <Loader2 className="animate-spin" size={16} /> : <Send size={16} />}Review transfer</button>
              </form>)}</Loadable>
          </Card>
          <Card title="Demo context simulator" action={<FlaskConical size={16} className="text-azure-400" />}>
            <p className="mb-3 text-xs text-slate-400">Demonstration only: simulate unusual device or location signals to see the fraud engine react. Real deployments derive these automatically.</p>
            <button type="button" className="btn-secondary mb-3 w-full" onClick={() => setSim({ ...sim, open: !sim.open })}>{sim.open ? 'Hide controls' : 'Show controls'}</button>
            {sim.open && <div className="space-y-3">
              <Field label="Device"><select className="input" value={sim.device} onChange={(e) => setSim({ ...sim, device: e.target.value })}><option value="this">This browser (as signed in)</option><option value="new">Unrecognised new device</option></select></Field>
              <Field label="Location"><select className="input" value={sim.location} onChange={(e) => setSim({ ...sim, location: e.target.value })}><option value="">Home city (no change)</option>{CITIES.map((c) => <option key={c}>{c}</option>)}</select></Field></div>}
            {(sim.device === 'new' || sim.location) && <p className="mt-3 text-xs text-amber-300">Simulation active for the next transfer.</p>}
          </Card>
        </div>
      )}
      <ConfirmDialog open={confirm} title="Confirm transfer" confirmLabel="Send securely" busy={busy} onConfirm={send} onClose={() => setConfirm(false)}
        message={`Send ${inr(f.amount || 0)} to ${ben?.nickname || ''}? TrustGraph AI will analyse this transfer first and may ask for extra verification.`} />
    </>
  );
}
