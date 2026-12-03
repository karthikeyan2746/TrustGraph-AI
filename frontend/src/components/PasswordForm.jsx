import { useState } from 'react';
import { Loader2 } from 'lucide-react';
import { api, errMsg } from '../services/api.js';
import { useToast } from '../context/ToastContext.jsx';
import { Field } from './ui.jsx';

export default function PasswordForm() {
  const toast = useToast();
  const [f, setF] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState({});
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (f.newPassword.length < 10) v.newPassword = 'At least 10 characters';
    else if (!/[A-Za-z]/.test(f.newPassword) || !/\d/.test(f.newPassword)) v.newPassword = 'Use letters and digits';
    if (f.confirm !== f.newPassword) v.confirm = 'Passwords do not match';
    setErr(v); if (Object.keys(v).length) return;
    setBusy(true);
    try { await api.post('/api/profile/password', { currentPassword: f.currentPassword, newPassword: f.newPassword }); toast.success('Password changed. Other sessions were signed out.'); setF({ currentPassword: '', newPassword: '', confirm: '' }); }
    catch (er) { setErr({ currentPassword: errMsg(er) }); }
    finally { setBusy(false); }
  };
  return (
    <form onSubmit={submit} className="space-y-3">
      <Field label="Current password" error={err.currentPassword}><input type="password" autoComplete="current-password" className="input" value={f.currentPassword} onChange={set('currentPassword')} required /></Field>
      <Field label="New password" error={err.newPassword} hint="10+ characters with letters and digits"><input type="password" autoComplete="new-password" className="input" value={f.newPassword} onChange={set('newPassword')} required /></Field>
      <Field label="Confirm new password" error={err.confirm}><input type="password" autoComplete="new-password" className="input" value={f.confirm} onChange={set('confirm')} required /></Field>
      <button className="btn-primary" disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}Change password</button>
    </form>
  );
}
