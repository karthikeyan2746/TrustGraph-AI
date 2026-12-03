import { useEffect, useState } from 'react';
import { KeyRound, Loader2, RefreshCw } from 'lucide-react';
import { api, errMsg } from '../services/api.js';
import { useToast } from '../context/ToastContext.jsx';

/** OTP verification for MEDIUM-risk transfers. The "dev inbox" only works when the backend enables the mock delivery adapter. */
export default function StepUpForm({ tx, onDone }) {
  const toast = useToast();
  const [otp, setOtp] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [devInbox, setDevInbox] = useState(false);

  useEffect(() => { api.get('/api/dev/status').then((s) => setDevInbox(s.devOtpMailbox)).catch(() => {}); }, []);

  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setError('');
    try { const t = await api.post(`/api/transactions/${tx.id}/step-up`, { otp }); toast.success(t.status === 'COMPLETED' ? 'Verified - transfer completed' : 'Verification accepted'); onDone(t); }
    catch (err) { setError(errMsg(err)); if (['TOO_MANY_ATTEMPTS', 'OTP_EXPIRED'].includes(err.response?.data?.error?.code)) onDone(null); }
    finally { setBusy(false); }
  };
  const peek = async () => { try { const r = await api.get(`/api/dev/otp/${tx.reference}`); setOtp(r.otp); toast.info('DEV-ONLY: code filled from the mock inbox'); } catch (err) { toast.error(errMsg(err)); } };
  const resend = async () => { try { await api.post(`/api/transactions/${tx.id}/step-up/resend`); toast.success('A new code was sent'); } catch (err) { toast.error(errMsg(err)); } };

  return (
    <form onSubmit={submit} className="space-y-3 rounded-lg border border-amber-500/30 bg-amber-500/5 p-4">
      <p className="flex items-center gap-2 text-sm font-medium text-amber-200"><KeyRound size={16} />Additional verification required</p>
      <p className="text-xs text-slate-400">Enter the 6-digit code to confirm transfer {tx.reference}. Codes expire in 5 minutes and allow 3 attempts.</p>
      <div className="flex gap-2">
        <input className="input max-w-[11rem] text-center text-lg tracking-[0.4em]" inputMode="numeric" maxLength={6} pattern="[0-9]{6}" placeholder="------" value={otp} onChange={(e) => setOtp(e.target.value.replace(/\D/g, ''))} aria-label="Verification code" required />
        <button className="btn-primary" disabled={busy || otp.length !== 6}>{busy && <Loader2 className="animate-spin" size={16} />}Verify</button>
        <button type="button" className="btn-secondary" onClick={resend} title="Send a new code"><RefreshCw size={16} /></button>
      </div>
      {devInbox && <button type="button" className="text-xs text-azure-400 underline" onClick={peek}>DEV-ONLY: open mock inbox and fill the code</button>}
      {error && <p className="text-sm text-red-400" role="alert">{error}</p>}
    </form>
  );
}
